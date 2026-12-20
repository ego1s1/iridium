package com.iridium.core.data

import android.content.Context
import androidx.room.withTransaction
import com.iridium.core.common.AppClock
import com.iridium.core.common.IoDispatcher
import com.iridium.core.database.BookDao
import com.iridium.core.database.BookEntity
import com.iridium.core.database.ChapterTextDao
import com.iridium.core.database.IridiumDatabase
import com.iridium.core.model.BookError
import com.iridium.core.model.TocEntry
import com.iridium.epub.EpubBackend
import com.iridium.epub.InspectedEpub
import com.iridium.epub.nativecore.NativeEpub
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

/**
 * Filesystem scan + single-file import. The scan walks every linked tree,
 * re-inspects changed books, merges concurrent reader writes
 * (last-writer-wins on progress/bookmarks only), and prunes rows whose
 * files are gone — all in one transaction per pass. Import streams one
 * shared EPUB into app-private storage, then reuses the scan's
 * inspect/index path so imports behave exactly like scanned books.
 */
/** Rows deleted per statement; well under SQLite's bound-variable limit. */
private const val DELETE_CHUNK = 500

internal class LibraryScanUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: IridiumDatabase,
    private val bookDao: BookDao,
    private val chapterTextDao: ChapterTextDao,
    private val backend: EpubBackend,
    private val covers: EpubCoverGenerator,
    private val treeLister: LinkedTreeLister,
    private val sourceFactory: EpubSourceFactory,
    private val management: BookManagementUseCase,
    private val clock: AppClock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    // Broad catches are the contract here: any parser/IO surprise on one
    // book counts it failed (scan) or cleans up and rethrows as IOException
    // (import) instead of aborting the whole pass with a raw exception.
    @Suppress("TooGenericExceptionCaught")
    suspend fun indexFilesystem(
        onProgress: (done: Int, total: Int) -> Unit,
        /**
         * Source paths the user removed. A removed book is unlinked, not
         * deleted: the file is still on disk, so without this a scan would
         * find it again and put the row back.
         */
        removedPaths: Set<String> = emptySet(),
    ): IndexReport = withContext(ioDispatcher) {
        sweepOrphanImportCopies()
        val (discovered, walkFailed) = treeLister.listBooks()
        val removed = removedPaths
        val docs = if (removed.isEmpty()) {
            discovered
        } else {
            discovered.filterNot { it.uri.toString() in removed }
        }
        // Batch: one table fetch, one upsert, one emission.
        val snapshotMs = clock.wallNow()
        val knownById = bookDao.getAll().associateBy { it.id }
        // Group existing linked rows by canonical document key so overlapping
        // SAF trees reuse the row with the most recent reading progress and
        // prune any duplicate rows on commit.
        val existingByDocKey = knownById.values
            .filter { isLinkedSourcePath(it.id) }
            .groupBy { canonicalDocumentKey(android.net.Uri.parse(it.sourcePath)) }
            .mapValues { (_, group) ->
                group.maxWithOrNull(compareBy<BookEntity>({ it.progress > 0f }, { it.updatedAt }))!!
            }
        val uniqueDocs = docs
            .groupBy { canonicalDocumentKey(it.uri) }
            .values
            .map { group ->
                group.firstOrNull { it.uri.toString() in knownById } ?: group.first()
            }
        val rows = mutableListOf<BookEntity>()
        var failed = 0
        uniqueDocs.forEachIndexed { index, doc ->
            val uri = doc.uri.toString()
            val docKey = canonicalDocumentKey(doc.uri)
            try {
                val known = knownById[uri] ?: existingByDocKey[docKey]
                val row = if (
                    known != null &&
                    known.id == uri &&
                    known.error == null &&
                    known.sourceModified == doc.modified &&
                    known.coverPath?.let { File(it).isFile } == true
                ) {
                    // Fast path: healthy unchanged file with a live thumbnail.
                    // Error rows always re-inspect so transient failures retry.
                    known
                } else {
                    indexDocument(doc, known)
                }
                rows += row
                if (row.error != null) failed += 1
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed += 1
            }
            onProgress(index + 1, uniqueDocs.size)
        }
        // Re-read inside the write transaction — a reader progress write may
        // have landed after the snapshot, and last-writer-wins with stale
        // rows would eat it. Untouched rows need no merge. Reading inside
        // the txn closes the check-then-act window between getUpdatedSince
        // and upsertAll.
        // One transaction: crash/interleave can never leave book rows
        // without FTS or FTS without books. Cover files delete after
        // commit (file I/O must stay out of the DB transaction).
        val prunedLinked: List<BookEntity> = database.withTransaction {
            val fresh = bookDao.getUpdatedSince(snapshotMs).associateBy { it.id }
            val merged = rows.map { row ->
                val live = fresh[row.id]
                val snap = knownById[row.id]
                if (live != null && (live.updatedAt > (snap?.updatedAt ?: 0L))) {
                    row.copy(
                        progress = live.progress,
                        lastLocator = live.lastLocator,
                        updatedAt = live.updatedAt,
                        bookmarked = live.bookmarked,
                    )
                } else {
                    row
                }
            }
            val changed = merged.filter { row -> knownById[row.id] != row }
            if (changed.isNotEmpty()) bookDao.upsertAll(changed)
            pruneLocked(
                foundIdsOf = merged,
                knownById = knownById,
                walkFailed = walkFailed,
            )
        }
        prunedLinked.forEach { management.deleteCover(it.coverPath) }
        IndexReport(total = uniqueDocs.size, failed = failed)
    }

    /**
     * Imports one shared EPUB into app-private storage (`filesDir/books`).
     * The copy is streamed with a size cap; inspection/indexing reuse the
     * scan path, so imported books behave exactly like scanned ones. Prune
     * queries only touch `content://` rows, so imports survive rescans.
     */
    @Suppress("TooGenericExceptionCaught") // Same contract as indexFilesystem above.
    suspend fun importEpub(displayName: String, openStream: () -> java.io.InputStream?): String =
        withContext(ioDispatcher) {
            val name = sanitizeImportDisplayName(displayName)
            val id = UUID.randomUUID().toString()
            val booksDir = File(context.filesDir, IMPORT_DIR).apply { mkdirs() }
            requireFreeSpace(booksDir)
            val dest = File(booksDir, "$id.epub")
            val stream = openStream() ?: throw IOException("Unable to read $name")
            try {
                stream.use { input ->
                    dest.outputStream().use { output ->
                        copyCapped(input, output, MAX_IMPORT_BYTES)
                    }
                }
            } catch (e: CancellationException) {
                runCatching { dest.delete() }
                throw e
            } catch (e: IOException) {
                runCatching { dest.delete() }
                throw e
            }
            val now = clock.wallNow()
            try {
                // Deduplicate repeated imports of the same file (e.g. re-opening
                // an EPUB from a file manager or task restore after update):
                // reuse the existing imported row and keep its reading progress.
                val importedSize = dest.length()
                val existingDuplicate = bookDao.getAll().firstOrNull { existing ->
                    !isLinkedSourcePath(existing.id) &&
                        existing.sourceDisplayName == name &&
                        File(existing.sourcePath).let { it.isFile && it.length() == importedSize }
                }
                if (existingDuplicate != null) {
                    runCatching { dest.delete() }
                    return@withContext existingDuplicate.id
                }
                val inspected = sourceFactory.open(dest.absolutePath, name)
                    .use { source -> backend.inspect(source, name.substringBeforeLast('.')) }
                if (inspected.spineCount == 0 && inspected.chapters.isEmpty()) {
                    throw IOException("Not a readable EPUB: $name")
                }
                val coverPath = covers.generate(inspected.coverBytes, "import-$id")
                bookDao.upsert(
                    BookEntity(
                        id = id,
                        title = inspected.title,
                        author = inspected.author,
                        format = com.iridium.core.model.BookFormat.EPUB.name,
                        spineCount = inspected.spineCount,
                        sourcePath = dest.absolutePath,
                        coverPath = coverPath,
                        progress = 0f,
                        lastLocator = null,
                        sourceDisplayName = name,
                        sourceModified = dest.lastModified(),
                        tocJson = encodeToc(inspected.chapters.map { TocEntry(it.href, it.title) }),
                        error = null,
                        createdAt = now,
                        updatedAt = now,
                        bookmarked = false,
                    ),
                )
                id
            } catch (e: CancellationException) {
                runCatching { dest.delete() }
                throw e
            } catch (e: Exception) {
                runCatching { dest.delete() }
                throw (e as? IOException ?: IOException("Could not import $name", e))
            }
        }

    /**
     * Rejects an import before writing when free space is too low to hold it.
     * The stream length is unknown upfront, so this is a guard, not a promise.
     * A non-positive reading means the platform could not report space
     * (e.g. unit tests); it never blocks an import.
     */
    private fun requireFreeSpace(booksDir: File) {
        val free = runCatching { booksDir.usableSpace }.getOrDefault(Long.MAX_VALUE)
        if (free > 0 && free < MIN_IMPORT_FREE_BYTES) {
            throw IOException("Not enough free space to import")
        }
    }

    /**
     * Prunes rows deleted from the tree out from under us — never on a
     * failed walk, which would read as an empty folder and wipe rows the
     * user still owns. Anything not found is gone, whatever scheme its row
     * used (legacy rows included). FTS follows only linked books: legacy
     * file rows survive in the table (the DAO deletes content:// rows
     * only), so wiping their index would orphan live rows.
     *
     * Must run inside [IridiumDatabase.withTransaction]; returns the pruned
     * linked rows so cover files delete after commit.
     */
    private suspend fun pruneLocked(
        foundIdsOf: List<BookEntity>,
        knownById: Map<String, BookEntity>,
        walkFailed: Boolean,
    ): List<BookEntity> {
        if (walkFailed) return emptyList()
        val foundIds = foundIdsOf.map { it.id }.toSet()
        val pruned = knownById.values.filter { it.id !in foundIds }
        val prunedLinked = pruned.filter { isLinkedSourcePath(it.id) }
        if (foundIdsOf.isEmpty() && pruned.isNotEmpty()) {
            bookDao.deleteAllLinked()
        } else if (prunedLinked.isNotEmpty()) {
            // Delete exactly what vanished, in chunks: binding every id into
            // one `NOT IN` broke past SQLite's variable limit and also scanned
            // the whole table.
            prunedLinked.chunked(DELETE_CHUNK).forEach { chunk ->
                bookDao.deleteByIds(chunk.map { it.id })
            }
        }
        if (prunedLinked.isNotEmpty()) {
            prunedLinked.map { it.id }.chunked(DELETE_CHUNK).forEach { chunk ->
                chapterTextDao.deleteForBooks(chunk)
                database.chapterLayoutDao().deleteForBooks(chunk)
            }
        }
        return prunedLinked
    }

    /**
     * Inspects one linked document and builds its row WITHOUT writing, so the
     * caller batches every row into a single upsert. The URI is the stable id,
     * so rescans refresh rows instead of duplicating them, and progress /
     * bookmarks carry over via [existing].
     */
    private suspend fun indexDocument(doc: LinkedDocument, existing: BookEntity?): BookEntity {
        val uri = doc.uri.toString()
        val now = clock.wallNow()
        val coverId = linkedCoverId(uri)
        return try {
            val inspected = inspectDocument(doc)
            val coverPath = covers.generate(inspected.coverBytes, coverId)
                ?: existing?.coverPath?.takeIf { File(it).isFile }
            BookEntity(
                id = uri,
                title = inspected.title,
                author = inspected.author,
                format = com.iridium.core.model.BookFormat.EPUB.name,
                spineCount = inspected.spineCount,
                sourcePath = uri,
                coverPath = coverPath,
                progress = existing?.progress ?: 0f,
                lastLocator = existing?.lastLocator,
                sourceDisplayName = doc.name,
                sourceModified = doc.modified,
                tocJson = encodeToc(inspected.chapters.map { TocEntry(it.href, it.title) }),
                error = if (inspected.spineCount == 0 && inspected.chapters.isEmpty()) {
                    BookError.CORRUPT.name
                } else {
                    null
                },
                createdAt = existing?.createdAt ?: now,
                updatedAt = existing?.updatedAt ?: now,
                bookmarked = existing?.bookmarked ?: false,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Typed failure, not silence: keep the row so the user sees the
            // book, flagged for the detail screen's retry/remove path.
            BookEntity(
                id = uri,
                title = existing?.title ?: doc.name.substringBeforeLast('.'),
                author = existing?.author,
                format = com.iridium.core.model.BookFormat.EPUB.name,
                spineCount = 0,
                sourcePath = uri,
                coverPath = existing?.coverPath,
                progress = existing?.progress ?: 0f,
                lastLocator = existing?.lastLocator,
                sourceDisplayName = doc.name,
                sourceModified = doc.modified,
                tocJson = existing?.tocJson,
                error = BookError.CORRUPT.name,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                bookmarked = existing?.bookmarked ?: false,
            )
        }
    }

    /**
     * Reads metadata/cover/TOC for one document.
     *
     * Prefers the native core when the provider exposes a real file descriptor
     * and the native scan actually understood the book; otherwise falls back to
     * the JVM engine, which handles ZIP64 and every archive the native core
     * declines. Both paths are never-throw.
     */
    private fun inspectDocument(doc: LinkedDocument): InspectedEpub {
        val fallback = doc.name.substringBeforeLast('.')
        if (NativeEpub.isAvailable) {
            sourceFactory.withFileDescriptor(doc.uri.toString()) { fd ->
                NativeEpub.inspectFd(fd, fallback)
            }?.let { return it }
        }
        return sourceFactory.open(doc.uri.toString(), doc.name)
            .use { source -> backend.inspect(source, fallback) }
    }

    /**
     * Deletes import copies with no owning row (cancelled/failed imports or a
     * process kill between copy and upsert). Best-effort and never throws.
     */
    private suspend fun sweepOrphanImportCopies() {
        val booksDir = runCatching { File(context.filesDir, IMPORT_DIR) }.getOrNull()
            ?: return
        if (!booksDir.isDirectory) return
        val owned = runCatching { bookDao.getAll().map { it.sourcePath }.toSet() }
            .getOrDefault(emptySet())
        runCatching {
            booksDir.listFiles { file -> file.isFile && file.extension.equals("epub", true) }
                ?.forEach { file ->
                    if (file.absolutePath !in owned) runCatching { file.delete() }
                }
        }
    }
}

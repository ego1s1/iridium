package com.iridium.core.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.iridium.core.common.AppClock
import com.iridium.core.common.IoDispatcher
import com.iridium.core.database.BookDao
import com.iridium.core.database.ChapterTextDao
import com.iridium.core.database.IridiumDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import javax.inject.Inject

/**
 * Book lifecycle writes: progress/bookmark flags and full ebook deletion.
 * Deletes the underlying document or local file first, then removes the row,
 * thumbnail, and search index atomically.
 */
internal class BookManagementUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: IridiumDatabase,
    private val bookDao: BookDao,
    private val chapterTextDao: ChapterTextDao,
    private val annotations: AnnotationRepository,
    private val clock: AppClock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun updateProgress(id: String, progress: Float, locator: String?) {
        bookDao.updateProgress(id, progress.coerceIn(0f, 1f), locator, clock.wallNow())
    }

    suspend fun setBookmarked(id: String, bookmarked: Boolean) {
        bookDao.updateBookmark(id, bookmarked, clock.wallNow())
    }

    suspend fun toggleBookmarked(id: String) {
        bookDao.toggleBookmark(id, clock.wallNow())
    }

    /**
     * Deletes the underlying ebook file, then removes its row, thumbnail, and
     * search index atomically. Returns false if the provider refused deletion.
     */
    suspend fun removeBook(id: String): Boolean = withContext(ioDispatcher) {
        val row = bookDao.getById(id) ?: return@withContext true
        if (!deleteSourceFile(row.sourcePath)) {
            return@withContext false
        }
        database.withTransaction {
            annotations.deleteAllHighlights(id)
            annotations.deleteAllBookmarks(id)
            chapterTextDao.deleteForBook(id)
            database.chapterLayoutDao().deleteForBook(id)
            bookDao.deleteById(id)
        }
        deleteCover(row.coverPath)
        true
    }

    fun deleteCover(coverPath: String?) {
        if (coverPath != null) runCatching { File(coverPath).delete() }
    }

    /** Deletes a linked SAF document or local file. Returns true if deleted or already gone. */
    private fun deleteSourceFile(sourcePath: String): Boolean {
        if (isLinkedSourcePath(sourcePath)) {
            return try {
                DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(sourcePath))
            } catch (_: FileNotFoundException) {
                true
            } catch (_: SecurityException) {
                false
            } catch (_: UnsupportedOperationException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        }
        val file = if (sourcePath.startsWith("file://")) {
            Uri.parse(sourcePath).path?.let(::File) ?: File(sourcePath)
        } else {
            File(sourcePath)
        }
        return !file.exists() || runCatching { file.delete() }.getOrDefault(false)
    }
}

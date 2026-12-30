package com.iridium.core.data

import com.iridium.core.common.DefaultDispatcher
import com.iridium.core.common.safeCatching
import com.iridium.core.tts.NarrationChapter
import com.iridium.epub.engine.EpubBook
import com.iridium.epub.engine.HtmlText
import com.iridium.epub.engine.IridiumEpubEngine
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Reads chapters from a book for narration through one opened session.
 *
 * [openSession] opens the underlying source and book once; the returned
 * [NarrationBookSession] serves the spine and chapter text from that single
 * open until it is closed. Any failure yields a null session, an empty href
 * list, or a null chapter instead of throwing.
 */
@Singleton
class NarrationTextSource @Inject constructor(
    private val sourceFactory: EpubSourceFactory,
    private val engine: IridiumEpubEngine,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend fun openSession(sourcePath: String, displayName: String): NarrationBookSession? =
        withContext(defaultDispatcher) {
            val source = safeCatching { sourceFactory.open(sourcePath, displayName) }.getOrNull()
                ?: return@withContext null
            val book = safeCatching { engine.open(source, displayName) }.getOrNull()
            if (book == null) {
                safeCatching { source.close() }
                return@withContext null
            }
            NarrationBookSession(book, defaultDispatcher)
        }
}

/**
 * One open book for a narration session. Closing is idempotent; reads after
 * close yield an empty list or null.
 */
class NarrationBookSession internal constructor(
    private val book: EpubBook,
    private val defaultDispatcher: CoroutineDispatcher,
) : Closeable {

    private val closed = AtomicBoolean(false)

    fun hrefs(): List<String> {
        if (closed.get()) return emptyList()
        return safeCatching { book.chapterHrefs() }.getOrDefault(emptyList())
    }

    suspend fun chapter(href: String): NarrationChapter? = withContext(defaultDispatcher) {
        if (closed.get()) return@withContext null
        val bytes = safeCatching { book.chapterBytes(href) }.getOrNull()
            ?: return@withContext null
        if (bytes.size > MAX_CHAPTER_BYTES) return@withContext null

        val text = safeCatching { HtmlText.toPlainText(String(bytes, Charsets.UTF_8)) }
            .getOrNull() ?: return@withContext null

        NarrationChapter(href = href, title = null, plainText = text)
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            safeCatching { book.close() }
        }
    }

    private companion object {
        /** Same per-chapter byte cap as [ChapterIndexer]. */
        const val MAX_CHAPTER_BYTES = 4 * 1024 * 1024
    }
}

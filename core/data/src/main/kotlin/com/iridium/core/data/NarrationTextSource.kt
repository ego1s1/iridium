package com.iridium.core.data

import com.iridium.core.common.DefaultDispatcher
import com.iridium.core.common.safeCatching
import com.iridium.core.tts.NarrationChapter
import com.iridium.epub.engine.HtmlText
import com.iridium.epub.engine.IridiumEpubEngine
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Reads one chapter at a time from a book for narration.
 *
 * Opens the book once per call through the same pipeline as
 * [ChapterIndexer], but never walks the whole spine: hrefs come straight
 * from the opened book and a chapter read touches only that chapter.
 * Any failure yields an empty list or null instead of throwing.
 */
@Singleton
class NarrationTextSource @Inject constructor(
    private val sourceFactory: EpubSourceFactory,
    private val engine: IridiumEpubEngine,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend fun chapterHrefs(sourcePath: String, displayName: String): List<String> =
        withContext(defaultDispatcher) {
            val source = safeCatching { sourceFactory.open(sourcePath, displayName) }.getOrNull()
                ?: return@withContext emptyList()

            source.use { open ->
                val book = safeCatching { engine.open(open, displayName) }.getOrNull()
                    ?: return@withContext emptyList()
                try {
                    safeCatching { book.chapterHrefs() }.getOrNull() ?: emptyList()
                } finally {
                    safeCatching { book.close() }
                }
            }
        }

    suspend fun chapter(
        sourcePath: String,
        displayName: String,
        href: String,
    ): NarrationChapter? = withContext(defaultDispatcher) {
        val source = safeCatching { sourceFactory.open(sourcePath, displayName) }.getOrNull()
            ?: return@withContext null

        source.use { open ->
            val book = safeCatching { engine.open(open, displayName) }.getOrNull()
                ?: return@withContext null
            try {
                val bytes = safeCatching { book.chapterBytes(href) }.getOrNull()
                    ?: return@withContext null
                if (bytes.size > MAX_CHAPTER_BYTES) return@withContext null

                val text = safeCatching { HtmlText.toPlainText(String(bytes, Charsets.UTF_8)) }
                    .getOrNull() ?: return@withContext null

                NarrationChapter(href = href, title = null, plainText = text)
            } finally {
                safeCatching { book.close() }
            }
        }
    }

    private companion object {
        /** Same per-chapter byte cap as [ChapterIndexer]. */
        const val MAX_CHAPTER_BYTES = 4 * 1024 * 1024
    }
}

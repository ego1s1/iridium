package com.iridium.core.tts

/** One speakable unit of a chapter, in reading order. */
data class NarrationSegment(
    val chapterHref: String,
    val indexInChapter: Int,
    val text: String,
)

/** One chapter of plain text prepared for narration. */
data class NarrationChapter(
    val href: String,
    val title: String?,
    val plainText: String,
) {
    /** Speakable segments derived from [plainText] by [NarrationChunker]. */
    val segments: List<NarrationSegment>
        get() = NarrationChunker.chunk(this)
}

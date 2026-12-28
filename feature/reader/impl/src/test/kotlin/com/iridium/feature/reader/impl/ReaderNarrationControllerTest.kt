package com.iridium.feature.reader.impl

import com.iridium.core.tts.NarrationSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure narration math: resume segment lookup, page-target derivation, and
 * display/spine href translation. AudioTrack and WebView paths are covered
 * only on device.
 */
class ReaderNarrationControllerTest {

    private fun segment(index: Int, startWord: Int, wordCount: Int) = NarrationSegment(
        chapterHref = "ch1.xhtml",
        indexInChapter = index,
        text = "words",
        startWordIndex = startWord,
        wordCount = wordCount,
    )

    private val segments = listOf(
        segment(0, startWord = 0, wordCount = 10),
        segment(1, startWord = 10, wordCount = 5),
        segment(2, startWord = 15, wordCount = 20),
    )

    @Test
    fun `segment at word resolves boundaries`() {
        assertEquals(0, segmentIndexAtWord(segments, 0))
        assertEquals(0, segmentIndexAtWord(segments, 9))
        assertEquals(1, segmentIndexAtWord(segments, 10))
        assertEquals(1, segmentIndexAtWord(segments, 14))
        assertEquals(2, segmentIndexAtWord(segments, 15))
        assertEquals(2, segmentIndexAtWord(segments, 34))
    }

    @Test
    fun `segment at word clamps out-of-range input`() {
        assertEquals(0, segmentIndexAtWord(segments, -1))
        assertEquals(2, segmentIndexAtWord(segments, 35))
        assertEquals(2, segmentIndexAtWord(segments, 1000))
        assertEquals(-1, segmentIndexAtWord(emptyList(), 0))
    }

    @Test
    fun `resume segment follows chapter progression`() {
        assertEquals(0, resumeSegmentIndex(segments, 0f))
        // 0.5 * 35 words = word 17, inside the third segment.
        assertEquals(2, resumeSegmentIndex(segments, 0.5f))
        // 0.3 * 35 = word 10, the first word of the second segment.
        assertEquals(1, resumeSegmentIndex(segments, 0.3f))
        assertEquals(2, resumeSegmentIndex(segments, 1f))
        assertEquals(-1, resumeSegmentIndex(emptyList(), 0.5f))
    }

    @Test
    fun `resume segment with no words starts at the first segment`() {
        val silent = listOf(segment(0, startWord = 0, wordCount = 0))
        assertEquals(0, resumeSegmentIndex(silent, 0.9f))
    }

    @Test
    fun `page target maps segment fraction onto the chapter range`() {
        val range = 10..19
        assertEquals(10, pageTargetIndex(range, segmentStartWord = 0, totalWords = 100))
        assertEquals(15, pageTargetIndex(range, segmentStartWord = 50, totalWords = 100))
        assertEquals(19, pageTargetIndex(range, segmentStartWord = 99, totalWords = 100))
        assertEquals(19, pageTargetIndex(range, segmentStartWord = 100, totalWords = 100))
    }

    @Test
    fun `page target stays put for a single-position chapter`() {
        assertEquals(7, pageTargetIndex(7..7, segmentStartWord = 0, totalWords = 100))
        assertEquals(7, pageTargetIndex(7..7, segmentStartWord = 99, totalWords = 100))
    }

    @Test
    fun `page target is null without words or an empty range`() {
        assertNull(pageTargetIndex(10..19, segmentStartWord = 0, totalWords = 0))
        assertNull(pageTargetIndex(IntRange.EMPTY, segmentStartWord = 0, totalWords = 100))
    }

    @Test
    fun `spine index resolves normalized then filename matches`() {
        val links = listOf("OEBPS/ch1.xhtml", "OEBPS/ch2.xhtml", "OEBPS/ch3.xhtml")
        val spine = listOf("OEBPS/ch1.xhtml", "OEBPS/ch2.xhtml", "OEBPS/ch3.xhtml")
        assertEquals(1, spineIndexForDisplayHref("OEBPS/ch2.xhtml", links, spine))
        assertEquals(2, spineIndexForDisplayHref("ch3.xhtml", links, spine))
        assertEquals(0, spineIndexForDisplayHref("missing.xhtml", links, spine))
    }

    @Test
    fun `display href resolves the matching link or falls back to the spine href`() {
        val links = listOf("ch1.xhtml", "ch2.xhtml")
        assertEquals("ch2.xhtml", displayHrefForSpineHref("OEBPS/ch2.xhtml", links))
        assertEquals("OEBPS/ch9.xhtml", displayHrefForSpineHref("OEBPS/ch9.xhtml", links))
    }
}

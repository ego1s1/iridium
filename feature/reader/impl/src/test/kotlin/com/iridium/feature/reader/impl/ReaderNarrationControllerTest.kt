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
    fun `start fraction derives chapter offset from the explicit book position`() {
        val range = 10..19
        // 1-based book position 15 is page index 14, offset 4 of 10 in the chapter.
        assertEquals(0.4f, startFraction(15, range, 0.9f), 0.0001f)
        assertEquals(0f, startFraction(11, range, 0.9f), 0.0001f)
        assertEquals(0.9f, startFraction(20, range, 0.1f), 0.0001f)
    }

    @Test
    fun `start fraction falls back to in-chapter progression`() {
        assertEquals(0.3f, startFraction(null, 10..19, 0.3f), 0.0001f)
        assertEquals(0.3f, startFraction(15, null, 0.3f), 0.0001f)
        assertEquals(0.3f, startFraction(15, IntRange.EMPTY, 0.3f), 0.0001f)
        assertEquals(0f, startFraction(null, null, null), 0.0001f)
    }

    @Test
    fun `start fraction clamps at both ends`() {
        assertEquals(0f, startFraction(1, 10..19, 0.5f), 0.0001f)
        assertEquals(1f, startFraction(99, 10..19, 0.5f), 0.0001f)
        assertEquals(1f, startFraction(null, null, 1.5f), 0.0001f)
        assertEquals(0f, startFraction(null, null, -0.5f), 0.0001f)
    }

    private fun navDecision(
        playing: Boolean = true,
        paused: Boolean = false,
        incomingKey: String? = "ch1|6",
        lastSeenKey: String? = "ch1|5",
        startKey: String? = "ch1|5",
        isFirstEmission: Boolean = false,
        nowMs: Long = 10_000L,
        lastOwnSeekMs: Long = 0L,
        sessionAgeMs: Long = Long.MAX_VALUE,
        msSinceLastRestart: Long = Long.MAX_VALUE,
        restartsInWindow: Int = 0,
    ) = narrationNavDecision(
        playing = playing,
        paused = paused,
        incomingKey = incomingKey,
        lastSeenKey = lastSeenKey,
        startKey = startKey,
        isFirstEmission = isFirstEmission,
        nowMs = nowMs,
        lastOwnSeekMs = lastOwnSeekMs,
        sessionAgeMs = sessionAgeMs,
        msSinceLastRestart = msSinceLastRestart,
        restartsInWindow = restartsInWindow,
    )

    @Test
    fun `own seek echo inside the grace window is ignored`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(nowMs = 10_000L, lastOwnSeekMs = 9_500L),
        )
    }

    @Test
    fun `user turn while playing restarts from here`() {
        assertEquals(NarrationNavDecision.RestartFromHere, navDecision())
    }

    @Test
    fun `user turn while paused stops to idle`() {
        assertEquals(
            NarrationNavDecision.StopToIdle,
            navDecision(playing = false, paused = true),
        )
    }

    @Test
    fun `same locator emission is ignored`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(incomingKey = "ch1|5", lastSeenKey = "ch1|5"),
        )
    }

    @Test
    fun `first emission equal to the start locator is ignored`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(
                incomingKey = "ch1|5",
                lastSeenKey = null,
                startKey = "ch1|5",
                isFirstEmission = true,
            ),
        )
    }

    @Test
    fun `grace window boundary ignores at 1000 ms and acts after it`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(nowMs = 11_000L, lastOwnSeekMs = 10_000L),
        )
        assertEquals(
            NarrationNavDecision.RestartFromHere,
            navDecision(nowMs = 11_001L, lastOwnSeekMs = 10_000L),
        )
    }

    @Test
    fun `settling emission 500 ms after entering playing is ignored`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(sessionAgeMs = 500L),
        )
    }

    @Test
    fun `legitimate turn 3000 ms after entering playing restarts`() {
        assertEquals(
            NarrationNavDecision.RestartFromHere,
            navDecision(sessionAgeMs = 3000L),
        )
    }

    @Test
    fun `second restart 1000 ms after the first is ignored`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(sessionAgeMs = 3000L, msSinceLastRestart = 1000L),
        )
    }

    @Test
    fun `fourth restart inside the window stops to idle`() {
        assertEquals(
            NarrationNavDecision.StopToIdle,
            navDecision(sessionAgeMs = 3000L, restartsInWindow = 3),
        )
    }

    @Test
    fun `expired restart window allows restarting again`() {
        assertEquals(
            NarrationNavDecision.RestartFromHere,
            navDecision(
                sessionAgeMs = 3000L,
                msSinceLastRestart = 16_000L,
                restartsInWindow = 0,
            ),
        )
    }

    @Test
    fun `locator change without an active session is ignored`() {
        assertEquals(
            NarrationNavDecision.Ignore,
            navDecision(playing = false, paused = false),
        )
        assertEquals(NarrationNavDecision.Ignore, navDecision(incomingKey = null))
    }

    @Test
    fun `auto turn needs a later target page and the throttle interval`() {
        assertEquals(true, shouldAutoTurnPage(6, 5, nowMs = 10_000L, lastAutoTurnMs = 0L))
        assertEquals(false, shouldAutoTurnPage(5, 5, nowMs = 10_000L, lastAutoTurnMs = 0L))
        assertEquals(false, shouldAutoTurnPage(4, 5, nowMs = 10_000L, lastAutoTurnMs = 0L))
        assertEquals(false, shouldAutoTurnPage(null, 5, nowMs = 10_000L, lastAutoTurnMs = 0L))
        assertEquals(false, shouldAutoTurnPage(6, 5, nowMs = 1_499L, lastAutoTurnMs = 0L))
        assertEquals(true, shouldAutoTurnPage(6, 5, nowMs = 1_500L, lastAutoTurnMs = 0L))
        assertEquals(false, shouldAutoTurnPage(6, 5, nowMs = 2_499L, lastAutoTurnMs = 1_000L))
    }

    @Test
    fun `head tracker advances normally`() {
        val tracker = PlaybackHeadTracker()
        assertEquals(100L, tracker.pollRaw(100))
        assertEquals(250L, tracker.pollRaw(250))
        assertEquals(250L, tracker.pollRaw(250))
    }

    @Test
    fun `head tracker reset to zero mid-stream does not jump`() {
        val tracker = PlaybackHeadTracker()
        assertEquals(5_000L, tracker.pollRaw(5_000))
        assertEquals(5_000L, tracker.pollRaw(0))
        assertEquals(5_100L, tracker.pollRaw(100))
    }

    @Test
    fun `head tracker genuine wrap near max advances by the small delta`() {
        val tracker = PlaybackHeadTracker()
        val nearMax = Int.MAX_VALUE - 500
        assertEquals(nearMax.toLong(), tracker.pollRaw(nearMax))
        val wrapped = Int.MIN_VALUE + 400
        assertEquals(nearMax.toLong() + 901L, tracker.pollRaw(wrapped))
    }

    @Test
    fun `audio write failure covers non-positive and sub-frame returns`() {
        assertEquals(true, isAudioWriteFailure(0))
        assertEquals(true, isAudioWriteFailure(-1))
        assertEquals(true, isAudioWriteFailure(1))
        assertEquals(true, isAudioWriteFailure(7))
        assertEquals(false, isAudioWriteFailure(8))
        assertEquals(false, isAudioWriteFailure(8192))
    }

    @Test
    fun `display href resolves the matching link or falls back to the spine href`() {
        val links = listOf("ch1.xhtml", "ch2.xhtml")
        assertEquals("ch2.xhtml", displayHrefForSpineHref("OEBPS/ch2.xhtml", links))
        assertEquals("OEBPS/ch9.xhtml", displayHrefForSpineHref("OEBPS/ch9.xhtml", links))
    }
}

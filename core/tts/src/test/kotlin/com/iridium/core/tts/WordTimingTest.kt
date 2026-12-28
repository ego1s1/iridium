package com.iridium.core.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class WordTimingTest {

    @Test
    fun `start of the segment is the first word`() {
        assertEquals(0, WordTiming.wordOffsetAt("one two three four", elapsedMs = 0, durationMs = 1000))
        assertEquals(0, WordTiming.wordOffsetAt("one two three four", elapsedMs = -50, durationMs = 1000))
    }

    @Test
    fun `middle of the segment lands on a later word`() {
        // Four equal-length words over 1000ms.
        assertEquals(1, WordTiming.wordOffsetAt("one two six ten", elapsedMs = 375, durationMs = 1000))
        assertEquals(2, WordTiming.wordOffsetAt("one two six ten", elapsedMs = 625, durationMs = 1000))
    }

    @Test
    fun `end of the segment clamps to the last word`() {
        assertEquals(3, WordTiming.wordOffsetAt("one two three four", elapsedMs = 1000, durationMs = 1000))
        assertEquals(3, WordTiming.wordOffsetAt("one two three four", elapsedMs = 5000, durationMs = 1000))
    }

    @Test
    fun `zero or negative duration and empty text return the first word`() {
        assertEquals(0, WordTiming.wordOffsetAt("one two three", elapsedMs = 500, durationMs = 0))
        assertEquals(0, WordTiming.wordOffsetAt("one two three", elapsedMs = 500, durationMs = -1))
        assertEquals(0, WordTiming.wordOffsetAt("", elapsedMs = 500, durationMs = 1000))
        assertEquals(0, WordTiming.wordOffsetAt("   ", elapsedMs = 500, durationMs = 1000))
    }

    @Test
    fun `a single word is always the first word`() {
        assertEquals(0, WordTiming.wordOffsetAt("hello", elapsedMs = 999, durationMs = 1000))
        assertEquals(0, WordTiming.wordOffsetAt("hello", elapsedMs = 1000, durationMs = 1000))
    }

    @Test
    fun `longer words weigh more than an equal split would suggest`() {
        // Weights are 11, 2 and 2. Halfway through, the long first word is
        // still being spoken, where an equal split by word count would
        // already be on the second word.
        assertEquals(0, WordTiming.wordOffsetAt("abcdefghij a b", elapsedMs = 500, durationMs = 1000))
        // Once the long word finishes, the short words follow quickly.
        assertEquals(1, WordTiming.wordOffsetAt("abcdefghij a b", elapsedMs = 800, durationMs = 1000))
        assertEquals(2, WordTiming.wordOffsetAt("abcdefghij a b", elapsedMs = 950, durationMs = 1000))
    }
}

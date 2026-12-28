package com.iridium.core.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class GeneratedSpeechTest {

    @Test
    fun `durationMs derives from sample count and rate`() {
        assertEquals(1000L, GeneratedSpeech(ShortArray(24000), sampleRateHz = 24000).durationMs)
        assertEquals(500L, GeneratedSpeech(ShortArray(12000), sampleRateHz = 24000).durationMs)
        assertEquals(0L, GeneratedSpeech(ShortArray(0), sampleRateHz = 24000).durationMs)
    }

    @Test
    fun `durationMs is zero when the rate is unknown`() {
        assertEquals(0L, GeneratedSpeech(ShortArray(4410), sampleRateHz = 0).durationMs)
    }
}

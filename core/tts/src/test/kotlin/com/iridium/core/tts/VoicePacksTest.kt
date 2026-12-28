package com.iridium.core.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePacksTest {

    @Test
    fun `system pack has zero download size`() {
        val system = VoicePacks.byId("system-default")
        assertEquals(EngineKind.SYSTEM, system?.engine)
        assertEquals(0L, system?.downloadSizeBytes)
        assertEquals(0, system?.sampleRateHz)
        assertNull(system?.sha256)
    }

    @Test
    fun `kokoro pack is Apache licensed`() {
        assertEquals("Apache-2.0", VoicePacks.byId("kokoro-en-int8")?.licenseName)
    }

    @Test
    fun `every non-system pack has a positive sample rate`() {
        val downloadable = VoicePacks.all.filter { it.engine != EngineKind.SYSTEM }
        assertTrue(downloadable.isNotEmpty())
        assertTrue(downloadable.all { it.sampleRateHz > 0 })
    }

    @Test
    fun `curated packs carry the listed sizes and rates`() {
        assertEquals(21_100_000L, VoicePacks.byId("piper-en-us-ljspeech-int8")?.downloadSizeBytes)
        assertEquals(22050, VoicePacks.byId("piper-en-us-ljspeech-int8")?.sampleRateHz)
        assertEquals(142_000_000L, VoicePacks.byId("kokoro-en-int8")?.downloadSizeBytes)
        assertEquals(24000, VoicePacks.byId("kokoro-en-int8")?.sampleRateHz)
        assertEquals(27_600_000L, VoicePacks.byId("kitten-nano-en-int8")?.downloadSizeBytes)
        assertEquals(24000, VoicePacks.byId("kitten-nano-en-int8")?.sampleRateHz)
        assertEquals(198_000_000L, VoicePacks.byId("pocket-en-int8")?.downloadSizeBytes)
        assertEquals(24000, VoicePacks.byId("pocket-en-int8")?.sampleRateHz)
    }

    @Test
    fun `byId round-trips every pack and misses unknown ids`() {
        for (pack in VoicePacks.all) {
            assertEquals(pack, VoicePacks.byId(pack.id))
        }
        assertNull(VoicePacks.byId("no-such-voice"))
    }

    @Test
    fun `forLanguage en returns the english packs`() {
        assertEquals(
            setOf(
                "system-default",
                "piper-en-us-ljspeech-int8",
                "kokoro-en-int8",
                "kitten-nano-en-int8",
                "pocket-en-int8",
            ),
            VoicePacks.forLanguage("en").map { it.id }.toSet(),
        )
        assertTrue(VoicePacks.forLanguage("fr").isEmpty())
    }
}

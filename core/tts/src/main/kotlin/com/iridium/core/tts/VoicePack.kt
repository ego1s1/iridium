package com.iridium.core.tts

/** Synthesis backend a voice pack runs on. */
enum class EngineKind { SYSTEM, PIPER, KOKORO, KITTEN, POCKET }

/** A platform-provided or downloadable voice. A sample rate of 0 means the engine defines it. */
data class VoicePack(
    val id: String,
    val displayName: String,
    val engine: EngineKind,
    val languageTag: String,
    val sampleRateHz: Int,
    val downloadSizeBytes: Long,
    val licenseName: String,
    val sha256: String?,
)

/** Curated voice registry for the scaffold. Hashes stay null until assets are vendored. */
object VoicePacks {

    val all: List<VoicePack> = listOf(
        VoicePack(
            id = "system-default",
            displayName = "System default",
            engine = EngineKind.SYSTEM,
            languageTag = "en",
            sampleRateHz = 0,
            downloadSizeBytes = 0L,
            licenseName = "platform",
            sha256 = null,
        ),
        VoicePack(
            id = "piper-en-us-ljspeech-int8",
            displayName = "English (US), LJ Speech, int8",
            engine = EngineKind.PIPER,
            languageTag = "en-US",
            sampleRateHz = 22050,
            downloadSizeBytes = 21_100_000L,
            licenseName = "public-domain-data-voice",
            sha256 = null,
        ),
        VoicePack(
            id = "kokoro-en-int8",
            displayName = "English, int8, 11 voices",
            engine = EngineKind.KOKORO,
            languageTag = "en",
            sampleRateHz = 24000,
            downloadSizeBytes = 103_248_205L,
            licenseName = "Apache-2.0",
            sha256 = "c9f0dd393615805b0bab050c340834d5e684e732aec91c0e860cd30e982c08bd",
        ),
        VoicePack(
            id = "kitten-nano-en-int8",
            displayName = "English nano, int8",
            engine = EngineKind.KITTEN,
            languageTag = "en",
            sampleRateHz = 24000,
            downloadSizeBytes = 27_600_000L,
            licenseName = "Apache-2.0",
            sha256 = null,
        ),
        VoicePack(
            id = "pocket-en-int8",
            displayName = "English, int8",
            engine = EngineKind.POCKET,
            languageTag = "en",
            sampleRateHz = 24000,
            downloadSizeBytes = 198_000_000L,
            licenseName = "CC-BY-4.0",
            sha256 = null,
        ),
    )

    fun byId(id: String): VoicePack? = all.firstOrNull { it.id == id }

    fun forLanguage(tag: String): List<VoicePack> {
        val wanted = tag.trim().lowercase()
        if (wanted.isEmpty()) return emptyList()
        return all.filter { pack ->
            val language = pack.languageTag.lowercase()
            language.isNotEmpty() && matchesLanguage(language, wanted)
        }
    }

    private fun matchesLanguage(language: String, wanted: String): Boolean =
        language == wanted || language.startsWith("$wanted-") || wanted.startsWith("$language-")
}

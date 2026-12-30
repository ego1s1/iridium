package com.iridium.core.tts

/** Synthesized PCM audio for one utterance. */
class GeneratedSpeech(
    val samples: ShortArray,
    val sampleRateHz: Int,
) {
    /** Utterance length in milliseconds, or 0 when the rate is unknown. */
    val durationMs: Long
        get() = if (sampleRateHz <= 0) 0L else samples.size.toLong() * 1000L / sampleRateHz

    override fun equals(other: Any?): Boolean {
        if (other !is GeneratedSpeech) return false
        return sampleRateHz == other.sampleRateHz && samples.contentEquals(other.samples)
    }

    override fun hashCode(): Int = 31 * sampleRateHz + samples.contentHashCode()
}

/** A synthesis call exceeded its deadline and was abandoned by the engine. */
class SynthesisTimeoutException(message: String) : Exception(message)

/**
 * Blocking per-utterance synthesis, called from a producer thread.
 *
 * Implementations must bound every call: a wedged native call throws
 * [SynthesisTimeoutException] instead of blocking forever. Empty audio is
 * reserved for blank text or a missing voice. Other failures may throw.
 */
interface SpeechEngine {
    fun availableVoices(): List<VoicePack>

    fun synthesize(text: String, voice: VoicePack, speed: Float = 1f): GeneratedSpeech
}

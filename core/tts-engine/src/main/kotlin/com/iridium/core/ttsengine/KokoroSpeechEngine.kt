package com.iridium.core.ttsengine

import com.iridium.core.common.IoDispatcher
import com.iridium.core.tts.EngineKind
import com.iridium.core.tts.GeneratedSpeech
import com.iridium.core.tts.SpeechEngine
import com.iridium.core.tts.VoicePack
import com.iridium.core.tts.VoicePacks
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * [SpeechEngine] backed by a vendored native inference runtime running the
 * Kokoro English int8 model installed by [VoiceDownloader].
 *
 * One native instance is created lazily from the installed model directory
 * and shared by every call. Synthesis itself is serialized behind a mutex
 * and runs on the IO dispatcher, so callers only ever block their own
 * producer thread. A missing model or empty audio yields silence
 * (`GeneratedSpeech(ShortArray(0), 24000)`) rather than an exception.
 */
class KokoroSpeechEngine(
    private val store: VoiceModelStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SpeechEngine {

    private val synthMutex = Mutex()
    private val initLock = Any()

    @Volatile
    private var nativeTts: OfflineTts? = null

    override fun availableVoices(): List<VoicePack> {
        if (!store.isInstalled(VoiceDownloader.KOKORO_EN_VOICE_ID)) return emptyList()
        return listOfNotNull(VoicePacks.byId(VoiceDownloader.KOKORO_EN_VOICE_ID))
    }

    override fun synthesize(text: String, voice: VoicePack, speed: Float): GeneratedSpeech {
        if (text.isBlank() || voice.engine != EngineKind.KOKORO) {
            return GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
        }
        return runBlocking {
            synthMutex.withLock {
                withContext(ioDispatcher) {
                    synthesizeBlocking(text.trim(), speed.coerceAtLeast(MIN_SPEED))
                }
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun synthesizeBlocking(text: String, speed: Float): GeneratedSpeech {
        val tts = ensureNativeTts() ?: return GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
        return try {
            val audio = tts.generate(text, sid = SPEAKER_ID, speed = speed)
            if (audio.samples.isEmpty()) {
                GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
            } else {
                val samples = ShortArray(audio.samples.size) { index ->
                    (audio.samples[index] * FULL_SCALE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
                val rate = audio.sampleRate.takeIf { it > 0 } ?: SAMPLE_RATE_HZ
                GeneratedSpeech(samples, rate)
            }
        } catch (_: Exception) {
            GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
        } catch (_: LinkageError) {
            GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
        }
    }

    /**
     * Builds the native instance on first use. The native constructor
     * throws [IllegalArgumentException] for unreadable model files, which
     * is treated as not-ready (null) instead of crashing the caller.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun ensureNativeTts(): OfflineTts? {
        nativeTts?.let { return it }
        synchronized(initLock) {
            nativeTts?.let { return it }
            val modelDir = store.installDir(VoiceDownloader.KOKORO_EN_VOICE_ID)
            if (!store.isInstalled(VoiceDownloader.KOKORO_EN_VOICE_ID)) return null
            val created = try {
                OfflineTts(config = kokoroConfig(modelDir))
            } catch (_: IllegalArgumentException) {
                return null
            } catch (_: Exception) {
                return null
            } catch (_: LinkageError) {
                return null
            }
            nativeTts = created
            return created
        }
    }

    private fun kokoroConfig(modelDir: File): OfflineTtsConfig = OfflineTtsConfig(
        model = OfflineTtsModelConfig(
            kokoro = OfflineTtsKokoroModelConfig(
                model = File(modelDir, "model.int8.onnx").absolutePath,
                voices = File(modelDir, "voices.bin").absolutePath,
                tokens = File(modelDir, "tokens.txt").absolutePath,
                dataDir = File(modelDir, "espeak-ng-data").absolutePath,
                lexicon = "",
                lang = "",
                lengthScale = 1.0f,
            ),
            numThreads = NUM_THREADS,
            debug = false,
            provider = "cpu",
        ),
        ruleFsts = "",
        ruleFars = "",
        maxNumSentences = 1,
        silenceScale = 0.2f,
    )

    companion object {
        private const val SAMPLE_RATE_HZ = 24000
        private const val SPEAKER_ID = 0
        private const val MIN_SPEED = 0.5f
        private const val NUM_THREADS = 4
        private const val FULL_SCALE = 32767f
    }
}

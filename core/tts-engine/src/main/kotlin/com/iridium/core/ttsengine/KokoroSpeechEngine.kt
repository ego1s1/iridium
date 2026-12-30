package com.iridium.core.ttsengine

import com.iridium.core.common.IoDispatcher
import com.iridium.core.tts.EngineKind
import com.iridium.core.tts.GeneratedSpeech
import com.iridium.core.tts.SpeechEngine
import com.iridium.core.tts.SynthesisTimeoutException
import com.iridium.core.tts.VoicePack
import com.iridium.core.tts.VoicePacks
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Minimal handle over the native synthesis runtime so tests can fake
 * blocking and returning behavior without native code.
 */
internal interface NativeTtsHandle {
    val sampleRateHz: Int

    /** Raw PCM samples in roughly [-1, 1], as produced by the native runtime. */
    fun generate(text: String, speakerId: Int, speed: Float): FloatArray
}

/** Creates native handles from the installed model directory. */
internal fun interface NativeTtsFactory {
    fun create(modelDir: File): NativeTtsHandle
}

private class OfflineTtsHandle(
    private val tts: OfflineTts,
) : NativeTtsHandle {
    override val sampleRateHz: Int = KokoroSpeechEngine.SAMPLE_RATE_HZ

    override fun generate(text: String, speakerId: Int, speed: Float): FloatArray =
        tts.generate(text, sid = speakerId, speed = speed).samples
}

/**
 * [SpeechEngine] backed by a vendored native inference runtime running the
 * Kokoro English int8 model installed by [VoiceDownloader].
 *
 * One native handle and its dedicated single-thread executor are created
 * lazily and shared by every call, serialized behind a mutex on the IO
 * dispatcher. Each native generate runs on that executor under a deadline
 * scaled to the text length. A call that misses its deadline throws
 * [SynthesisTimeoutException], abandons the wedged executor and handle, and
 * the next call lazily builds a fresh pair. A missing model, a failed
 * initialization inside its backoff window, or empty audio yields silence
 * (`GeneratedSpeech(ShortArray(0), 24000)`) rather than an exception.
 *
 * Texts over [MAX_TEXT_CHARS] are split on sentence boundaries (a single
 * over-long sentence is hard-split) and the per-piece samples concatenated.
 * A piece that returns no samples contributes nothing and is logged.
 */
class KokoroSpeechEngine internal constructor(
    private val store: VoiceModelStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nativeFactory: NativeTtsFactory = NativeTtsFactory { modelDir ->
        OfflineTtsHandle(OfflineTts(config = kokoroConfig(modelDir)))
    },
    private val timeoutMsForLength: (textLength: Int) -> Long = { textLength ->
        (textLength * MS_PER_CHAR).coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)
    },
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val log: (String) -> Unit = {},
) : SpeechEngine {

    private class NativeSession(
        val handle: NativeTtsHandle,
        val executor: ExecutorService,
    )

    private val synthMutex = Mutex()
    private val initLock = Any()

    @Volatile
    private var session: NativeSession? = null

    @Volatile
    private var lastInitFailureMs: Long? = null

    override fun availableVoices(): List<VoicePack> {
        if (!store.isInstalled(VoiceDownloader.KOKORO_EN_VOICE_ID)) return emptyList()
        return listOfNotNull(VoicePacks.byId(VoiceDownloader.KOKORO_EN_VOICE_ID))
    }

    override fun synthesize(text: String, voice: VoicePack, speed: Float): GeneratedSpeech {
        if (text.isBlank() || voice.engine != EngineKind.KOKORO) {
            return GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
        }
        // runBlocking is only the bridge from this blocking interface to the
        // suspending mutex/dispatcher routing; the bounded wait itself runs
        // inside the IO-dispatcher block below.
        return runBlocking {
            synthMutex.withLock {
                withContext(ioDispatcher) {
                    synthesizeBlocking(text.trim(), speed.coerceAtLeast(MIN_SPEED))
                }
            }
        }
    }

    private fun synthesizeBlocking(text: String, speed: Float): GeneratedSpeech {
        val active = ensureSession() ?: return GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)
        val rate = active.handle.sampleRateHz.takeIf { it > 0 } ?: SAMPLE_RATE_HZ
        val pieces = splitText(text)
        if (pieces.size > 1) {
            log("split ${text.length} chars into ${pieces.size} pieces")
        }
        val chunks = pieces.map { piece -> generatePiece(active, piece, speed) }
        val total = chunks.sumOf { it.size }
        val samples = ShortArray(total)
        var offset = 0
        for (chunk in chunks) {
            chunk.copyInto(samples, destinationOffset = offset)
            offset += chunk.size
        }
        return GeneratedSpeech(samples, rate)
    }

    private fun generatePiece(session: NativeSession, piece: String, speed: Float): ShortArray {
        val timeoutMs = timeoutMsForLength(piece.length)
        val future = session.executor.submit<FloatArray> {
            session.handle.generate(piece, SPEAKER_ID, speed)
        }
        val raw = try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            abandonWedgedSession(session, piece.length, timeoutMs)
            throw SynthesisTimeoutException(
                "native synthesis timed out after ${timeoutMs}ms for ${piece.length} chars",
            )
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            log("native synthesis interrupted for ${piece.length} chars")
            return ShortArray(0)
        } catch (error: ExecutionException) {
            log("native synthesis failed for ${piece.length} chars: ${error.cause}")
            return ShortArray(0)
        }
        if (raw.isEmpty()) {
            log("native synthesis returned no samples for ${piece.length} chars")
            return ShortArray(0)
        }
        return ShortArray(raw.size) { index ->
            (raw[index] * FULL_SCALE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private fun abandonWedgedSession(session: NativeSession, textLength: Int, timeoutMs: Long) {
        session.executor.shutdownNow()
        // The wedged handle is leaked without release() because freeing it while generate() runs risks a native crash.
        synchronized(initLock) {
            if (this.session === session) this.session = null
        }
        log("abandoned wedged native synthesis after ${timeoutMs}ms for $textLength chars; fresh instance on next call")
    }

    /**
     * Builds the native session on first use. The native constructor throws
     * [IllegalArgumentException] for unreadable model files, which is treated
     * as not-ready (null) instead of crashing the caller, and repeated calls
     * inside the backoff window skip reconstruction entirely.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun ensureSession(): NativeSession? {
        session?.let { return it }
        synchronized(initLock) {
            session?.let { return it }
            if (!store.isInstalled(VoiceDownloader.KOKORO_EN_VOICE_ID)) return null
            val failedAt = lastInitFailureMs
            if (failedAt != null && clockMs() - failedAt < INIT_BACKOFF_MS) {
                log("native init backoff engaged; skipping reconstruction")
                return null
            }
            val created = try {
                NativeSession(
                    handle = nativeFactory.create(store.installDir(VoiceDownloader.KOKORO_EN_VOICE_ID)),
                    executor = Executors.newSingleThreadExecutor(DAEMON_THREAD_FACTORY),
                )
            } catch (error: Exception) {
                lastInitFailureMs = clockMs()
                log("native init failed: $error")
                return null
            } catch (error: LinkageError) {
                lastInitFailureMs = clockMs()
                log("native init failed: $error")
                return null
            }
            session = created
            lastInitFailureMs = null
            log("native TTS initialized")
            return created
        }
    }

    /** Splits [text] into pieces of at most [MAX_TEXT_CHARS] on sentence boundaries where possible. */
    private fun splitText(text: String): List<String> {
        if (text.length <= MAX_TEXT_CHARS) return listOf(text)
        val pieces = mutableListOf<String>()
        var current = StringBuilder()
        for (sentence in sentencesOf(text)) {
            if (sentence.length > MAX_TEXT_CHARS) {
                if (current.isNotEmpty()) {
                    pieces += current.toString()
                    current = StringBuilder()
                }
                pieces += hardSplit(sentence)
            } else if (current.length + sentence.length <= MAX_TEXT_CHARS) {
                current.append(sentence)
            } else {
                pieces += current.toString()
                current = StringBuilder(sentence)
            }
        }
        if (current.isNotEmpty()) pieces += current.toString()
        return pieces.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun hardSplit(text: String): List<String> =
        text.chunked(MAX_TEXT_CHARS)

    private fun sentencesOf(text: String): List<String> {
        val sentences = mutableListOf<String>()
        var start = 0
        for (index in text.indices) {
            val terminator = text[index] in ".!?…"
            val boundary = terminator && (index == text.lastIndex || text[index + 1] == ' ')
            if (boundary) {
                sentences += text.substring(start, index + 1)
                start = index + 1
            }
        }
        if (start < text.length) sentences += text.substring(start)
        return sentences.filter { it.isNotBlank() }
    }

    companion object {
        internal const val SAMPLE_RATE_HZ = 24000
        private const val SPEAKER_ID = 0
        private const val MIN_SPEED = 0.5f
        private const val FULL_SCALE = 32767f
        private const val MAX_TEXT_CHARS = 800
        private const val MS_PER_CHAR = 120L
        private const val MIN_TIMEOUT_MS = 15_000L
        private const val MAX_TIMEOUT_MS = 120_000L
        private const val INIT_BACKOFF_MS = 30_000L

        private val DAEMON_THREAD_FACTORY = ThreadFactory { runnable ->
            Thread(runnable, "kokoro-tts").apply { isDaemon = true }
        }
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

private const val NUM_THREADS = 4

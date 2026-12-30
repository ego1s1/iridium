package com.iridium.core.ttsengine

import com.iridium.core.tts.GeneratedSpeech
import com.iridium.core.tts.SynthesisTimeoutException
import com.iridium.core.tts.VoicePacks
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class KokoroSpeechEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val voice = VoicePacks.byId(VoiceDownloader.KOKORO_EN_VOICE_ID)!!
    private val store: VoiceModelStore
        get() = VoiceModelStore(tempFolder.root)

    @Before
    fun installFakeModel() {
        val installDir = store.installDir(VoiceDownloader.KOKORO_EN_VOICE_ID)
        for (relative in VoiceModelStore.REQUIRED_FILES) {
            val file = File(installDir, relative)
            file.parentFile?.mkdirs()
            file.writeBytes(byteArrayOf(1))
        }
    }

    @Test
    fun `wedged generate times out and next call uses a fresh handle`() {
        val factoryCount = AtomicInteger(0)
        val factory = NativeTtsFactory {
            val instance = factoryCount.incrementAndGet()
            FakeHandle(
                generate = {
                    if (instance == 1) {
                        Thread.sleep(WEDGED_MS)
                        floatArrayOf(0f)
                    } else {
                        floatArrayOf(0.5f)
                    }
                },
            )
        }
        val engine = KokoroSpeechEngine(
            store = store,
            ioDispatcher = Dispatchers.IO,
            nativeFactory = factory,
            timeoutMsForLength = { TEST_TIMEOUT_MS },
            log = {},
        )

        assertThrows(SynthesisTimeoutException::class.java) {
            engine.synthesize("hello", voice)
        }
        assertEquals(1, factoryCount.get())

        val recovered = engine.synthesize("hello", voice)

        assertEquals(2, factoryCount.get())
        assertEquals(listOf(16383.toShort()), recovered.samples.toList())
        assertEquals(FakeHandle.SAMPLE_RATE_HZ, recovered.sampleRateHz)
    }

    @Test
    fun `long text is split and pieces concatenated in order`() {
        val seen = mutableListOf<String>()
        val callCount = AtomicInteger(0)
        val factory = NativeTtsFactory {
            FakeHandle(
                generate = { text ->
                    seen += text
                    val piece = callCount.incrementAndGet()
                    FloatArray(PIECE_SAMPLES) { piece / 10f }
                },
            )
        }
        val engine = KokoroSpeechEngine(
            store = store,
            ioDispatcher = Dispatchers.IO,
            nativeFactory = factory,
            timeoutMsForLength = { TEST_TIMEOUT_MS },
            log = {},
        )
        val text = SENTENCE.repeat(SENTENCE_COUNT)

        val speech = engine.synthesize(text, voice)

        assertTrue(seen.size > 1)
        assertTrue(seen.all { it.length <= 800 })
        assertEquals(text.trim(), seen.joinToString(" ").replace(Regex("\\s+"), " "))
        val expected = ShortArray(seen.size * PIECE_SAMPLES) { index ->
            val piece = index / PIECE_SAMPLES + 1
            (piece / 10f * FULL_SCALE).toInt().toShort()
        }
        assertEquals(expected.toList(), speech.samples.toList())
    }

    @Test
    fun `failed init backs off for 30 seconds before retrying`() {
        var nowMs = 1_000L
        val factoryCount = AtomicInteger(0)
        val factory = NativeTtsFactory {
            factoryCount.incrementAndGet()
            throw IllegalArgumentException("unreadable model")
        }
        val engine = KokoroSpeechEngine(
            store = store,
            ioDispatcher = Dispatchers.IO,
            nativeFactory = factory,
            timeoutMsForLength = { TEST_TIMEOUT_MS },
            clockMs = { nowMs },
            log = {},
        )

        assertEquals(EMPTY, engine.synthesize("hello", voice))
        assertEquals(1, factoryCount.get())

        assertEquals(EMPTY, engine.synthesize("hello", voice))
        assertEquals(1, factoryCount.get())

        nowMs += 30_001L
        assertEquals(EMPTY, engine.synthesize("hello", voice))
        assertEquals(2, factoryCount.get())
    }

    private class FakeHandle(
        private val generate: (text: String) -> FloatArray,
    ) : NativeTtsHandle {
        override val sampleRateHz: Int = SAMPLE_RATE_HZ

        override fun generate(text: String, speakerId: Int, speed: Float): FloatArray =
            generate(text)

        companion object {
            const val SAMPLE_RATE_HZ = 24_000
        }
    }

    private companion object {
        const val TEST_TIMEOUT_MS = 300L
        const val WEDGED_MS = 5_000L
        const val PIECE_SAMPLES = 2
        const val SENTENCE_COUNT = 120
        const val FULL_SCALE = 32767f
        const val SENTENCE = "Alpha bravo charlie delta echo. "
        val EMPTY = GeneratedSpeech(ShortArray(0), 24_000)
    }
}

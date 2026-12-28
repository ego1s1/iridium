package com.iridium.feature.reader.impl

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.iridium.core.data.EpubSourceFactory
import com.iridium.core.data.NarrationTextSource
import com.iridium.core.tts.GeneratedSpeech
import com.iridium.core.tts.SpeechEngine
import com.iridium.core.tts.VoicePack
import com.iridium.epub.engine.IridiumEpubEngine
import kotlinx.coroutines.Dispatchers

/** No voices installed: every read-aloud start reports the voice missing. */
internal class FakeSpeechEngine(
    private val voices: List<VoicePack> = emptyList(),
) : SpeechEngine {

    override fun availableVoices(): List<VoicePack> = voices

    override fun synthesize(text: String, voice: VoicePack, speed: Float): GeneratedSpeech =
        GeneratedSpeech(ShortArray(0), SAMPLE_RATE_HZ)

    private companion object {
        const val SAMPLE_RATE_HZ = 24_000
    }
}

/** Real chapter source over a Robolectric context; never called in VM tests. */
internal fun testNarrationTextSource(): NarrationTextSource {
    val context = ApplicationProvider.getApplicationContext<Context>()
    return NarrationTextSource(
        EpubSourceFactory(context),
        IridiumEpubEngine(),
        Dispatchers.Unconfined,
    )
}

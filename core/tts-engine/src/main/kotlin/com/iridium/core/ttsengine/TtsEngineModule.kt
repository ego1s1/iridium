package com.iridium.core.ttsengine

import android.content.Context
import com.iridium.core.common.IoDispatcher
import com.iridium.core.tts.SpeechEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Singleton bindings for the downloadable-voice engine.
 *
 * The model store roots at `filesDir/tts-voices`, so downloaded packs stay
 * in app-private storage. The IO dispatcher comes from the app-wide
 * dispatcher bindings.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object TtsEngineModule {

    @Provides
    @Singleton
    fun provideVoiceModelStore(@ApplicationContext context: Context): VoiceModelStore =
        VoiceModelStore(File(context.filesDir, VOICE_MODELS_DIR))

    @Provides
    @Singleton
    fun provideVoiceDownloader(
        store: VoiceModelStore,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): VoiceDownloader = VoiceDownloader(store, ioDispatcher)

    @Provides
    @Singleton
    fun provideSpeechEngine(
        store: VoiceModelStore,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): SpeechEngine = KokoroSpeechEngine(store, ioDispatcher)

    private const val VOICE_MODELS_DIR = "tts-voices"
}

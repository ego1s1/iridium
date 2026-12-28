package com.iridium.core.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class NarrationReducerTest {

    @Test
    fun `happy path loads plays advances pauses resumes and stops`() {
        var state: NarrationState = NarrationState.Idle
        state = NarrationReducer.reduce(state, NarrationEvent.LoadVoice("kokoro-en-int8"))
        assertEquals(NarrationState.LoadingVoice("kokoro-en-int8"), state)
        state = NarrationReducer.reduce(state, NarrationEvent.VoiceReady)
        assertEquals(NarrationState.Ready("kokoro-en-int8"), state)
        state = NarrationReducer.reduce(state, NarrationEvent.Play)
        assertEquals(NarrationState.Playing("kokoro-en-int8", 0), state)
        state = NarrationReducer.reduce(state, NarrationEvent.SegmentFinished)
        assertEquals(NarrationState.Playing("kokoro-en-int8", 1), state)
        state = NarrationReducer.reduce(state, NarrationEvent.Pause)
        assertEquals(NarrationState.Paused("kokoro-en-int8", 1), state)
        state = NarrationReducer.reduce(state, NarrationEvent.Play)
        assertEquals(NarrationState.Playing("kokoro-en-int8", 1), state)
        state = NarrationReducer.reduce(state, NarrationEvent.Stop)
        assertEquals(NarrationState.Idle, state)
    }

    @Test
    fun `play from ready starts at segment zero`() {
        val state = NarrationReducer.reduce(
            NarrationState.Ready("kokoro-en-int8"),
            NarrationEvent.Play,
        )
        assertEquals(NarrationState.Playing("kokoro-en-int8", 0), state)
    }

    @Test
    fun `illegal events are no-ops`() {
        assertEquals(
            NarrationState.Idle,
            NarrationReducer.reduce(NarrationState.Idle, NarrationEvent.Play),
        )
        assertEquals(
            NarrationState.Ready("kokoro-en-int8"),
            NarrationReducer.reduce(NarrationState.Ready("kokoro-en-int8"), NarrationEvent.Pause),
        )
        assertEquals(
            NarrationState.Paused("kokoro-en-int8", 3),
            NarrationReducer.reduce(
                NarrationState.Paused("kokoro-en-int8", 3),
                NarrationEvent.SegmentFinished,
            ),
        )
    }

    @Test
    fun `voice failure lands in failed`() {
        val state = NarrationReducer.reduce(
            NarrationState.LoadingVoice("kokoro-en-int8"),
            NarrationEvent.VoiceFailed("pack missing"),
        )
        assertEquals(NarrationState.Failed("pack missing"), state)
    }

    @Test
    fun `segment failure lands in failed and stop returns to idle`() {
        val failed = NarrationReducer.reduce(
            NarrationState.Playing("kokoro-en-int8", 2),
            NarrationEvent.SegmentFailed("synthesis crashed"),
        )
        assertEquals(NarrationState.Failed("synthesis crashed"), failed)
        assertEquals(
            NarrationState.Idle,
            NarrationReducer.reduce(failed, NarrationEvent.Stop),
        )
    }
}

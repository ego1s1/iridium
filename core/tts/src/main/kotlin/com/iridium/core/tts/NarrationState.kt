package com.iridium.core.tts

/** Playback state for one chapter narration session. */
sealed interface NarrationState {
    data object Idle : NarrationState

    data class LoadingVoice(val voiceId: String) : NarrationState

    data class Ready(val voiceId: String) : NarrationState

    data class Playing(val voiceId: String, val segmentIndex: Int) : NarrationState

    data class Paused(val voiceId: String, val segmentIndex: Int) : NarrationState

    data class Failed(val reason: String) : NarrationState
}

/** Events that drive [NarrationState] through [NarrationReducer]. */
sealed interface NarrationEvent {
    data class LoadVoice(val voiceId: String) : NarrationEvent

    data object VoiceReady : NarrationEvent

    data class VoiceFailed(val reason: String) : NarrationEvent

    data object Play : NarrationEvent

    data object Pause : NarrationEvent

    data object SegmentFinished : NarrationEvent

    data class SegmentFailed(val reason: String) : NarrationEvent

    data object Stop : NarrationEvent
}

/** Pure reducer for [NarrationState]. Illegal transitions return the state unchanged. */
object NarrationReducer {

    fun reduce(state: NarrationState, event: NarrationEvent): NarrationState = when (event) {
        is NarrationEvent.Stop -> NarrationState.Idle
        is NarrationEvent.LoadVoice -> loadVoice(state, event.voiceId)
        is NarrationEvent.VoiceReady -> when (state) {
            is NarrationState.LoadingVoice -> NarrationState.Ready(state.voiceId)
            else -> state
        }
        is NarrationEvent.VoiceFailed -> when (state) {
            is NarrationState.LoadingVoice -> NarrationState.Failed(event.reason)
            else -> state
        }
        is NarrationEvent.Play -> when (state) {
            is NarrationState.Ready -> NarrationState.Playing(state.voiceId, segmentIndex = 0)
            is NarrationState.Paused -> NarrationState.Playing(state.voiceId, state.segmentIndex)
            else -> state
        }
        is NarrationEvent.Pause -> when (state) {
            is NarrationState.Playing -> NarrationState.Paused(state.voiceId, state.segmentIndex)
            else -> state
        }
        is NarrationEvent.SegmentFinished -> when (state) {
            is NarrationState.Playing ->
                NarrationState.Playing(state.voiceId, state.segmentIndex + 1)
            else -> state
        }
        is NarrationEvent.SegmentFailed -> when (state) {
            is NarrationState.Playing -> NarrationState.Failed(event.reason)
            else -> state
        }
    }

    private fun loadVoice(state: NarrationState, voiceId: String): NarrationState = when (state) {
        NarrationState.Idle,
        is NarrationState.Ready,
        is NarrationState.Failed,
        -> NarrationState.LoadingVoice(voiceId)
        else -> state
    }
}

package com.reechi.platform.voice

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Abstraction over the voice SDK. Phase 5A ships an Agora-backed `actual`
 * for Android and iOS; web uses a no-op (room observers / chat still work,
 * just no audio path). Swapping to LiveKit or Daily later means writing
 * one new `actual` and changing the DI binding — no caller needs to change.
 */
interface VoiceEngine {
    val state: StateFlow<VoiceState>

    /** Speakers in the channel (excluding self), with their last audio level. */
    val remoteSpeakers: Flow<List<RemoteSpeaker>>

    suspend fun join(config: JoinConfig)
    suspend fun leave()

    /** Toggle local mic. Audience role should default to muted. */
    fun setMicEnabled(enabled: Boolean)

    /** Speakerphone vs earpiece. Defaults to speaker on (most users want it). */
    fun setSpeakerEnabled(enabled: Boolean)
}

data class JoinConfig(
    val channel: String,
    val token: String,
    val uid: Long,
    val asPublisher: Boolean,
    /** Bitrate hint. Caller passes 16000 in Data Saver mode, 32000 otherwise. */
    val opusBitrateBps: Int = 32_000,
)

data class RemoteSpeaker(
    val uid: Long,
    val volume: Int,        // 0..255, raw Agora scale
    val isSpeaking: Boolean,
)

sealed interface VoiceState {
    data object Idle : VoiceState
    data object Joining : VoiceState
    data class Joined(val channel: String) : VoiceState
    data class Failed(val reason: String) : VoiceState
}

/**
 * Default no-op engine. Used on web (no Agora SDK on Wasm yet) and in unit
 * tests. Lets the entire feature compile and run; just no audio.
 */
class NoopVoiceEngine : VoiceEngine {
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    override val state: StateFlow<VoiceState> = _state.asStateFlow()
    override val remoteSpeakers: Flow<List<RemoteSpeaker>> =
        kotlinx.coroutines.flow.flowOf(emptyList())

    override suspend fun join(config: JoinConfig) {
        _state.value = VoiceState.Joined(config.channel)
    }
    override suspend fun leave() { _state.value = VoiceState.Idle }
    override fun setMicEnabled(enabled: Boolean) {}
    override fun setSpeakerEnabled(enabled: Boolean) {}
}

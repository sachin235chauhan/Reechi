package app.reechi.core.voice

import app.reechi.core.common.DomainResult
import kotlinx.coroutines.flow.Flow

/**
 * Voice transport abstraction. The rest of the app codes against this; we
 * swap implementations (Agora -> LiveKit -> 100ms) by binding a different
 * VoiceFactory in DI.
 */
interface Voice {
    suspend fun join(channel: String, token: String, uid: Int): DomainResult<Unit>
    suspend fun leave(): DomainResult<Unit>
    suspend fun setMicMuted(muted: Boolean)

    /** Lifecycle events: who joined/left, errors. */
    fun events(): Flow<VoiceEvent>

    /** Per-uid audio levels (0..255), for mic-glow rings. Throttle in UI. */
    fun audioLevels(): Flow<Map<Int, Int>>
}

sealed interface VoiceEvent {
    data class UserJoined(val uid: Int)              : VoiceEvent
    data class UserLeft(val uid: Int, val reason: String?) : VoiceEvent
    data class MicMuted(val uid: Int, val muted: Boolean)  : VoiceEvent
    data class Error(val message: String, val code: Int)   : VoiceEvent
    data object Reconnecting : VoiceEvent
    data object Reconnected  : VoiceEvent
}

/**
 * Platform-supplied factory. Android binds AgoraVoiceAndroid, iOS binds
 * AgoraVoiceIos, both in Phase 5 once we have a real Agora app id.
 */
expect class VoiceFactory() {
    fun create(appId: String): Voice
}

package app.reechi.core.voice

import app.reechi.core.common.DomainResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * No-op Voice for previews, screenshot tests, and smoke runs without a
 * real Agora app id. Replaced by AgoraVoice* in Phase 5.
 */
internal object StubVoice : Voice {
    private val _events = MutableSharedFlow<VoiceEvent>(extraBufferCapacity = 8)
    private val _levels = MutableStateFlow<Map<Int, Int>>(emptyMap())

    override suspend fun join(channel: String, token: String, uid: Int) = DomainResult.Ok(Unit)
    override suspend fun leave() = DomainResult.Ok(Unit)
    override suspend fun setMicMuted(muted: Boolean) {}
    override fun events() = _events.asSharedFlow()
    override fun audioLevels() = _levels.asStateFlow()
}

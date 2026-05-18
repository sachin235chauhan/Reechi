package com.reechi.platform.voice

import android.content.Context
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android implementation backed by Agora RTC SDK. Produced and consumed
 * exclusively through the [VoiceEngine] interface — callers must never see
 * an `RtcEngine` reference.
 */
class AgoraVoiceEngine(
    private val context: Context,
    private val appId: String,
) : VoiceEngine {

    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    override val state: StateFlow<VoiceState> = _state.asStateFlow()

    private val _remote = MutableSharedFlow<List<RemoteSpeaker>>(
        replay = 1,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val remoteSpeakers: Flow<List<RemoteSpeaker>> = _remote.asSharedFlow()

    private var rtc: RtcEngine? = null

    private val handler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int) {
            _state.value = VoiceState.Joined(channel)
        }
        override fun onLeaveChannel(stats: RtcStats?) { _state.value = VoiceState.Idle }
        override fun onError(err: Int) { _state.value = VoiceState.Failed("Agora error $err") }
        override fun onAudioVolumeIndication(
            speakers: Array<out AudioVolumeInfo>?,
            totalVolume: Int,
        ) {
            val mapped = speakers?.map {
                RemoteSpeaker(uid = it.uid.toLong(), volume = it.volume, isSpeaking = it.volume > 30)
            }.orEmpty()
            _remote.tryEmit(mapped)
        }
    }

    override suspend fun join(config: JoinConfig) {
        _state.value = VoiceState.Joining
        val engine = rtc ?: RtcEngine.create(
            RtcEngineConfig().apply {
                mContext = this@AgoraVoiceEngine.context
                mAppId = this@AgoraVoiceEngine.appId
                mEventHandler = handler
            },
        ).also {
            it.setChannelProfile(Constants.CHANNEL_PROFILE_LIVE_BROADCASTING)
            it.enableAudio()
            it.enableAudioVolumeIndication(/* interval = */ 300, /* smooth = */ 3, /* report_vad = */ true)
            it.setAudioProfile(
                Constants.AUDIO_PROFILE_DEFAULT,
                Constants.AUDIO_SCENARIO_GAME_STREAMING,
            )
            rtc = it
        }
        // Bitrate hint: data-saver mode passes 16k (Opus mono).
        engine.adjustRecordingSignalVolume(100)
        engine.setParameters("""{"che.audio.opus.bitrate":${config.opusBitrateBps}}""")

        val opts = ChannelMediaOptions().apply {
            clientRoleType =
                if (config.asPublisher) Constants.CLIENT_ROLE_BROADCASTER
                else Constants.CLIENT_ROLE_AUDIENCE
            autoSubscribeAudio = true
            publishMicrophoneTrack = config.asPublisher
        }
        engine.joinChannel(config.token, config.channel, config.uid.toInt(), opts)
    }

    override suspend fun leave() {
        rtc?.leaveChannel()
    }

    override fun setMicEnabled(enabled: Boolean) {
        rtc?.muteLocalAudioStream(!enabled)
    }

    override fun setSpeakerEnabled(enabled: Boolean) {
        rtc?.setEnableSpeakerphone(enabled)
    }
}

package com.reechi.feature.room

import com.arkivanov.mvikotlin.core.store.Reducer
import com.arkivanov.mvikotlin.core.store.Store
import com.arkivanov.mvikotlin.core.store.StoreFactory
import com.arkivanov.mvikotlin.extensions.coroutines.CoroutineExecutor
import com.reechi.data.room.LiveRoomSession
import com.reechi.data.room.dto.ChatBroadcastDto
import com.reechi.data.room.dto.RoomMemberDto
import com.reechi.data.room.dto.RoomSnapshotDto
import com.reechi.platform.voice.VoiceEngine
import com.reechi.platform.voice.VoiceState
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * MVI store for the Voice Room screen.
 *
 *   Intent  — what the user does (toggle mic, submit chat, leave)
 *   State   — what the screen renders
 *   Action  — internal triggers (snapshot arrived, member list changed, ...)
 *   Msg     — reducer-only messages (immutable)
 *   Label   — one-shot side effects (join voice channel, navigate back)
 *
 * The Executor wires three live flows from the data layer:
 *   session.snapshot   → triggers JoinVoice label and seeds members
 *   session.members    → continuous member list updates
 *   session.chatMessages → appended to chat log
 *   voice.state        → mirrored into UI for connection indicator
 */
internal interface RoomStore : Store<RoomStore.Intent, RoomStore.State, RoomStore.Label> {

    sealed interface Intent {
        data object Started : Intent
        data object ToggleMic : Intent
        data object ToggleSpeaker : Intent
        data object Leave : Intent
        data class ChatDraftChanged(val text: String) : Intent
        data object ChatSubmit : Intent
    }

    data class State(
        val isLoading: Boolean = true,
        val title: String = "",
        val members: List<RoomMemberDto> = emptyList(),
        val chat: List<ChatBroadcastDto> = emptyList(),
        val draft: String = "",
        val isMicEnabled: Boolean = false,
        val isSpeakerEnabled: Boolean = true,
        val voiceState: VoiceState = VoiceState.Idle,
        val errorMessage: String? = null,
    ) {
        val canSendChat: Boolean get() = draft.trim().isNotEmpty() && draft.length <= 500
    }

    sealed interface Label {
        data class JoinVoice(
            val channel: String,
            val token: String,
            val uid: Long,
            val asPublisher: Boolean,
        ) : Label

        data object Left : Label
    }
}

internal class RoomStoreFactory(
    private val storeFactory: StoreFactory,
    private val session: LiveRoomSession,
    private val voice: VoiceEngine,
    private val roomId: String,
    private val isDataSaverOn: () -> Boolean,
) {
    fun create(): RoomStore = object :
        RoomStore,
        Store<RoomStore.Intent, RoomStore.State, RoomStore.Label>
        by storeFactory.create(
            name = "RoomStore",
            initialState = RoomStore.State(),
            executorFactory = ::Executor,
            reducer = ReducerImpl,
        ) {}

    private sealed interface Msg {
        data class SnapshotApplied(val snapshot: RoomSnapshotDto) : Msg
        data class MembersChanged(val members: List<RoomMemberDto>) : Msg
        data class ChatAppended(val message: ChatBroadcastDto) : Msg
        data class DraftChanged(val text: String) : Msg
        data object DraftCleared : Msg
        data class MicChanged(val enabled: Boolean) : Msg
        data class SpeakerChanged(val enabled: Boolean) : Msg
        data class VoiceChanged(val state: VoiceState) : Msg
        data class ErrorChanged(val message: String?) : Msg
    }

    private inner class Executor :
        CoroutineExecutor<RoomStore.Intent, Nothing, RoomStore.State, Msg, RoomStore.Label>() {

        override fun executeIntent(intent: RoomStore.Intent) {
            when (intent) {
                RoomStore.Intent.Started -> wireFlows()
                RoomStore.Intent.ToggleMic -> {
                    val enabled = !state().isMicEnabled
                    voice.setMicEnabled(enabled)
                    dispatch(Msg.MicChanged(enabled))
                }
                RoomStore.Intent.ToggleSpeaker -> {
                    val enabled = !state().isSpeakerEnabled
                    voice.setSpeakerEnabled(enabled)
                    dispatch(Msg.SpeakerChanged(enabled))
                }
                RoomStore.Intent.Leave -> {
                    scope.launch {
                        runCatching { session.stop() }
                        runCatching { voice.leave() }
                        publish(RoomStore.Label.Left)
                    }
                }
                is RoomStore.Intent.ChatDraftChanged -> dispatch(Msg.DraftChanged(intent.text))
                RoomStore.Intent.ChatSubmit -> {
                    val text = state().draft.trim()
                    if (text.isEmpty()) return
                    dispatch(Msg.DraftCleared)
                    val clientMsgId = nextClientMsgId()
                    scope.launch {
                        runCatching { session.sendChat(text, clientMsgId) }
                            .onFailure { dispatch(Msg.ErrorChanged(it.message ?: "Send failed")) }
                    }
                }
            }
        }

        private var wired = false
        private fun wireFlows() {
            if (wired) return
            wired = true

            session.snapshot
                .onEach { snap -> if (snap != null) {
                    dispatch(Msg.SnapshotApplied(snap))
                    publish(
                        RoomStore.Label.JoinVoice(
                            channel = snap.agoraChannel,
                            token = snap.agoraToken,
                            uid = snap.agoraUid,
                            asPublisher = true,
                        ),
                    )
                } }
                .launchIn(scope)

            session.members
                .onEach { dispatch(Msg.MembersChanged(it)) }
                .launchIn(scope)

            session.chatMessages
                .onEach { dispatch(Msg.ChatAppended(it)) }
                .launchIn(scope)

            voice.state
                .onEach { dispatch(Msg.VoiceChanged(it)) }
                .launchIn(scope)
        }
    }

    private object ReducerImpl : Reducer<RoomStore.State, Msg> {
        override fun RoomStore.State.reduce(msg: Msg): RoomStore.State = when (msg) {
            is Msg.SnapshotApplied -> copy(
                isLoading = false,
                members = msg.snapshot.members,
            )
            is Msg.MembersChanged -> copy(members = msg.members)
            is Msg.ChatAppended -> copy(chat = (chat + msg.message).takeLast(MAX_CHAT_BUFFER))
            is Msg.DraftChanged -> copy(draft = msg.text.take(500), errorMessage = null)
            Msg.DraftCleared -> copy(draft = "")
            is Msg.MicChanged -> copy(isMicEnabled = msg.enabled)
            is Msg.SpeakerChanged -> copy(isSpeakerEnabled = msg.enabled)
            is Msg.VoiceChanged -> copy(voiceState = msg.state)
            is Msg.ErrorChanged -> copy(errorMessage = msg.message)
        }
    }
}

private const val MAX_CHAT_BUFFER = 200

private var clientMsgCounter = 0L
private fun nextClientMsgId(): String =
    "c-${com.reechi.feature.room.epochMillis()}-${++clientMsgCounter}"

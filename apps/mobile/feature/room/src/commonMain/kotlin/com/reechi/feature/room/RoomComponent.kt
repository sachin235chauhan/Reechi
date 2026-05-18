package com.reechi.feature.room

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.arkivanov.mvikotlin.core.instancekeeper.getStore
import com.arkivanov.mvikotlin.core.store.StoreFactory
import com.arkivanov.mvikotlin.extensions.coroutines.labels
import com.arkivanov.mvikotlin.extensions.coroutines.stateFlow
import com.arkivanov.mvikotlin.main.store.DefaultStoreFactory
import com.reechi.data.room.LiveRoomSession
import com.reechi.platform.voice.JoinConfig
import com.reechi.platform.voice.VoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Public façade for the Voice Room screen. Owns:
 *   - the [LiveRoomSession] (WS messages)
 *   - the [VoiceEngine] (Agora channel)
 *   - the MVI [RoomStore] that orchestrates them.
 *
 * UI calls intent methods (`onMicToggled`, `onChatSubmit`, `onLeaveClicked`).
 * Side effects (navigation back) come through [onLeftRoom].
 */
class RoomComponent(
    componentContext: ComponentContext,
    private val roomId: String,
    private val session: LiveRoomSession,
    private val voice: VoiceEngine,
    private val isDataSaverOn: () -> Boolean,
    private val onLeftRoom: () -> Unit,
    storeFactory: StoreFactory = DefaultStoreFactory(),
) : ComponentContext by componentContext {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main).also {
        lifecycle.doOnDestroy { it.cancel() }
    }

    private val store = instanceKeeper.getStore {
        RoomStoreFactory(
            storeFactory = storeFactory,
            session = session,
            voice = voice,
            roomId = roomId,
            isDataSaverOn = isDataSaverOn,
        ).create()
    }

    val state: StateFlow<RoomStore.State> = store.stateFlow

    init {
        // Bind component lifecycle to start/stop the WS session deterministically.
        lifecycle.doOnStart {
            session.start()
            store.accept(RoomStore.Intent.Started)
        }
        lifecycle.doOnStop {
            scope.launch { session.stop() }
            scope.launch { voice.leave() }
        }

        store.labels
            .onEach { handleLabel(it) }
            .launchIn(scope)
    }

    // ─── Intents from the UI ─────────────────────────────

    fun onMicToggled() = store.accept(RoomStore.Intent.ToggleMic)
    fun onSpeakerToggled() = store.accept(RoomStore.Intent.ToggleSpeaker)
    fun onLeaveClicked() = store.accept(RoomStore.Intent.Leave)
    fun onChatDraftChanged(text: String) = store.accept(RoomStore.Intent.ChatDraftChanged(text))
    fun onChatSubmit() = store.accept(RoomStore.Intent.ChatSubmit)

    // ─── Side effects ────────────────────────────────────

    private fun handleLabel(label: RoomStore.Label) {
        when (label) {
            is RoomStore.Label.JoinVoice -> scope.launch {
                voice.join(
                    JoinConfig(
                        channel = label.channel,
                        token = label.token,
                        uid = label.uid,
                        asPublisher = label.asPublisher,
                        opusBitrateBps = if (isDataSaverOn()) 16_000 else 32_000,
                    ),
                )
            }
            is RoomStore.Label.Left -> onLeftRoom()
        }
    }
}

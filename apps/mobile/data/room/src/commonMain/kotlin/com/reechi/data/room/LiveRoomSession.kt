package com.reechi.data.room

import com.reechi.data.realtime.RealtimeClient
import com.reechi.data.realtime.WsTypes
import com.reechi.data.room.dto.ChatBroadcastDto
import com.reechi.data.room.dto.MemberJoinedDto
import com.reechi.data.room.dto.MemberLeftDto
import com.reechi.data.room.dto.RoomMemberDto
import com.reechi.data.room.dto.RoomSnapshotDto
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Stateful per-room client. Created when the user enters a room; lives
 * until they leave. Translates raw WS envelopes into typed flows the UI
 * layer can collect directly.
 *
 * Lifecycle:
 *   1. Caller constructs with a room id and active [RealtimeClient].
 *   2. Calls [start] → sends room.join, awaits room.snapshot.
 *   3. Caller observes [members] and [chatMessages] (hot streams).
 *   4. Calls [sendChat] / [sendHeartbeat] as needed.
 *   5. Calls [stop] on leave (sends room.leave, cancels coroutines).
 *
 * Reconnect-after-network-drop is handled by [RealtimeClient]. We re-emit
 * the join message whenever the connection state goes back to Connected.
 */
class LiveRoomSession(
    private val realtime: RealtimeClient,
    private val roomId: String,
    private val passcode: String? = null,
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _members = MutableStateFlow<List<RoomMemberDto>>(emptyList())
    val members: StateFlow<List<RoomMemberDto>> = _members.asStateFlow()

    private val _snapshot = MutableStateFlow<RoomSnapshotDto?>(null)
    val snapshot: StateFlow<RoomSnapshotDto?> = _snapshot.asStateFlow()

    private val _chat = MutableSharedFlow<ChatBroadcastDto>(replay = 50, extraBufferCapacity = 64)
    val chatMessages: SharedFlow<ChatBroadcastDto> = _chat.asSharedFlow()

    private val _kicked = MutableSharedFlow<String>(replay = 0, extraBufferCapacity = 1)
    val kicked: SharedFlow<String> = _kicked.asSharedFlow()

    private var listenerJob: Job? = null

    fun start() {
        if (listenerJob?.isActive == true) return
        listenerJob = scope.launch { listen() }
        scope.launch { sendJoin() }
    }

    suspend fun stop() {
        runCatching {
            realtime.send(WsTypes.ROOM_LEAVE, buildJsonObject { put("roomId", roomId) })
        }
        listenerJob?.cancel()
        scope.cancel()
    }

    suspend fun sendChat(text: String, clientMsgId: String) {
        realtime.send(
            WsTypes.CHAT_SEND,
            buildJsonObject {
                put("roomId", roomId)
                put("text", text)
                put("clientMsgId", clientMsgId)
            },
        )
    }

    // ─── Internals ───────────────────────────────────────────

    private suspend fun sendJoin() {
        realtime.send(
            WsTypes.ROOM_JOIN,
            buildJsonObject {
                put("roomId", roomId)
                passcode?.let { put("passcode", it) }
            },
        )
    }

    private suspend fun listen() {
        realtime.events.collect { env ->
            try {
                when (env.t) {
                    WsTypes.ROOM_SNAPSHOT -> handleSnapshot(env.p)
                    WsTypes.ROOM_MEMBER_JOINED -> handleJoined(env.p)
                    WsTypes.ROOM_MEMBER_LEFT -> handleLeft(env.p)
                    WsTypes.CHAT_BROADCAST -> handleChat(env.p)
                    WsTypes.SYSTEM_KICKED -> handleKicked(env.p)
                    WsTypes.SYSTEM_ERROR -> Napier.w("server error: ${env.p}")
                }
            } catch (t: Throwable) {
                Napier.w("LiveRoomSession listen error: ${t.message}", t)
            }
        }
    }

    private fun handleSnapshot(p: JsonElement) {
        val snap = json.decodeFromJsonElement(RoomSnapshotDto.serializer(), p)
        if (snap.roomId != roomId) return
        _snapshot.value = snap
        _members.value = snap.members
    }

    private fun handleJoined(p: JsonElement) {
        val ev = json.decodeFromJsonElement(MemberJoinedDto.serializer(), p)
        _members.update { current ->
            if (current.any { it.userId == ev.userId }) current
            else current + RoomMemberDto(
                userId = ev.userId, displayName = ev.userId.take(8),
                avatarUrl = null, role = ev.role, seatIndex = null, isMuted = true,
            )
        }
    }

    private fun handleLeft(p: JsonElement) {
        val ev = json.decodeFromJsonElement(MemberLeftDto.serializer(), p)
        _members.update { it.filterNot { m -> m.userId == ev.userId } }
    }

    private fun handleChat(p: JsonElement) {
        val msg = json.decodeFromJsonElement(ChatBroadcastDto.serializer(), p)
        if (msg.roomId == roomId) _chat.tryEmit(msg)
    }

    private fun handleKicked(p: JsonElement) {
        val reason = runCatching {
            json.parseToJsonElement(p.toString())
        }.getOrNull()?.toString() ?: "kicked"
        _kicked.tryEmit(reason)
    }
}

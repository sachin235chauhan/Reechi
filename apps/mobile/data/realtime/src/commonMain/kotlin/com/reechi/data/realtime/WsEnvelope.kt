package com.reechi.data.realtime

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Mirror of `packages/contracts/src/ws-protocol.ts`. Hand-kept in sync until
 * the openapi-generator pipeline lands (Phase 6).
 *
 * Wire format: { v, t, p, id?, ts? }
 */
@Serializable
data class WsEnvelope(
    val v: Int = WS_PROTO_VERSION,
    val t: String,
    val p: JsonElement,
    val id: String? = null,
    val ts: Long? = null,
)

const val WS_PROTO_VERSION: Int = 1

object WsTypes {
    // Client → Server
    const val AUTH_HELLO = "auth.hello"
    const val ROOM_JOIN = "room.join"
    const val ROOM_LEAVE = "room.leave"
    const val ROOM_HEARTBEAT = "room.heartbeat"
    const val CHAT_SEND = "chat.send"

    // Server → Client
    const val AUTH_OK = "auth.ok"
    const val AUTH_ERROR = "auth.error"
    const val ROOM_SNAPSHOT = "room.snapshot"
    const val ROOM_MEMBER_JOINED = "room.member.joined"
    const val ROOM_MEMBER_LEFT = "room.member.left"
    const val CHAT_BROADCAST = "chat.broadcast"
    const val GIFT_BROADCAST = "gift.broadcast"
    const val SYSTEM_ERROR = "system.error"
    const val SYSTEM_KICKED = "system.kicked"
}

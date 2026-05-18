package com.reechi.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Room(
    val id: RoomId,
    val hostId: UserId,
    val title: String,
    val description: String?,
    val coverUrl: String?,
    val type: RoomType,
    val category: String,
    val language: LanguageCode,
    val maxSeats: Int,
    val isLive: Boolean,
    val memberCount: Int = 0,
    val agoraChannel: String? = null,
)

@Serializable
@JvmInline
value class RoomId(val value: String)

@Serializable
enum class RoomType { PUBLIC, PRIVATE, PAID }

@Serializable
enum class RoomRole { HOST, CO_HOST, SPEAKER, AUDIENCE }

@Serializable
data class RoomMember(
    val user: User,
    val role: RoomRole,
    val seatIndex: Int?,    // null = audience
    val isMuted: Boolean,
)

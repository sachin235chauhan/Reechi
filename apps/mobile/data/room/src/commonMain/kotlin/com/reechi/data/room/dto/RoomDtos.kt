package com.reechi.data.room.dto

import com.reechi.domain.model.LanguageCode
import com.reechi.domain.model.Room
import com.reechi.domain.model.RoomId
import com.reechi.domain.model.RoomMember
import com.reechi.domain.model.RoomRole
import com.reechi.domain.model.RoomType
import com.reechi.domain.model.User
import com.reechi.domain.model.UserId
import kotlinx.serialization.Serializable

@Serializable
data class RoomDto(
    val id: String,
    val hostId: String,
    val title: String,
    val description: String? = null,
    val coverUrl: String? = null,
    val type: String,
    val category: String,
    val language: String,
    val maxSeats: Int,
    val memberCount: Int = 0,
    val isLive: Boolean,
) {
    fun toDomain(): Room = Room(
        id = RoomId(id),
        hostId = UserId(hostId),
        title = title,
        description = description,
        coverUrl = coverUrl,
        type = runCatching { RoomType.valueOf(type) }.getOrDefault(RoomType.PUBLIC),
        category = category,
        language = LanguageCode(language),
        maxSeats = maxSeats,
        isLive = isLive,
        memberCount = memberCount,
    )
}

@Serializable
data class RoomFeedDto(
    val items: List<RoomDto>,
    val nextCursor: String? = null,
)

@Serializable
data class JoinRoomRequestDto(val passcode: String? = null)

@Serializable
data class JoinRoomResponseDto(
    val room: RoomDto,
    val agoraToken: String,
    val agoraChannel: String,
    val expiresAt: Long,
)

@Serializable
data class RoomMemberDto(
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val role: String,
    val seatIndex: Int? = null,
    val isMuted: Boolean,
) {
    fun toDomain(): RoomMember = RoomMember(
        user = User(
            id = UserId(userId),
            username = userId,                  // username not in snapshot; backfilled later
            displayName = displayName,
            avatarUrl = avatarUrl,
            bio = null,
            language = LanguageCode("hi"),
            region = null,
            gender = null,
            level = 0,
            xp = 0,
            isVerified = false,
        ),
        role = runCatching { RoomRole.valueOf(role) }.getOrDefault(RoomRole.AUDIENCE),
        seatIndex = seatIndex,
        isMuted = isMuted,
    )
}

@Serializable
data class RoomSnapshotDto(
    val roomId: String,
    val members: List<RoomMemberDto>,
    val agoraToken: String,
    val agoraChannel: String,
    val agoraUid: Long,
    val expiresAt: Long,
)

@Serializable
data class ChatBroadcastDto(
    val roomId: String,
    val msgId: String,
    val userId: String,
    val text: String,
    val ts: Long,
)

@Serializable
data class MemberJoinedDto(val userId: String, val role: String)

@Serializable
data class MemberLeftDto(val userId: String)

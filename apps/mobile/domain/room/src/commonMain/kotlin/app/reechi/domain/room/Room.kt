package app.reechi.domain.room

import app.reechi.core.common.DomainResult
import app.reechi.domain.user.UserSummary
import kotlinx.coroutines.flow.Flow

enum class RoomRole { Host, CoHost, Speaker, Audience }
enum class RoomVisibility { Public, Private, FollowersOnly }

data class RoomSummary(
    val id: String,
    val title: String,
    val coverUrl: String?,
    val language: String,
    val category: String,
    val memberCount: Int,
    val onMicCount: Int,
    val isLive: Boolean,
)

data class MicSeat(
    val no: Int,
    val user: UserSummary?,
    val isMuted: Boolean,
    val isLocked: Boolean,
) {
    val isEmpty: Boolean get() = user == null && !isLocked
}

data class RoomSnapshot(
    val id: String,
    val title: String,
    val seats: List<MicSeat>,
    val audience: List<UserSummary>,
    val myRole: RoomRole,
)

data class RoomMessage(
    val id: String,
    val sender: UserSummary,
    val type: String,        // text | emoji | gift | system | game
    val body: String?,
    val payloadJson: String?,
    val createdAtMs: Long,
)

interface RoomRepository {
    fun observeRoom(roomId: String): Flow<RoomSnapshot?>
    fun observeMessages(roomId: String): Flow<List<RoomMessage>>

    suspend fun listLive(language: String?, category: String?): DomainResult<List<RoomSummary>>
    suspend fun join(roomId: String, password: String? = null): DomainResult<RoomSnapshot>
    suspend fun leave(roomId: String): DomainResult<Unit>

    suspend fun sendMessage(roomId: String, text: String): DomainResult<Unit>
    suspend fun takeSeat(roomId: String, seatNo: Int): DomainResult<Unit>
    suspend fun releaseSeat(roomId: String): DomainResult<Unit>
    suspend fun setMute(roomId: String, muted: Boolean): DomainResult<Unit>
    suspend fun kick(roomId: String, userId: String): DomainResult<Unit>
}

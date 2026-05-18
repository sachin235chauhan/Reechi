package com.reechi.domain.repository

import com.reechi.core.common.ReechiResult
import com.reechi.domain.model.Gift
import com.reechi.domain.model.GiftId
import com.reechi.domain.model.GiftSendResult
import com.reechi.domain.model.LanguageCode
import com.reechi.domain.model.Room
import com.reechi.domain.model.RoomId
import com.reechi.domain.model.RoomMember
import com.reechi.domain.model.User
import com.reechi.domain.model.UserId
import kotlinx.coroutines.flow.Flow

/**
 * Repository interfaces only — implementations live under `data/*` modules.
 * Domain knows nothing about Ktor, SQLDelight, Firebase or Agora.
 */
interface UserRepository {
    suspend fun me(): ReechiResult<User>
    suspend fun getUser(id: UserId): ReechiResult<User>
    suspend fun updateLanguage(code: LanguageCode): ReechiResult<Unit>
    suspend fun setInterests(interests: List<String>): ReechiResult<Unit>
}

interface RoomRepository {
    suspend fun discover(language: LanguageCode? = null, category: String? = null): ReechiResult<List<Room>>
    suspend fun getRoom(id: RoomId): ReechiResult<Room>
    suspend fun join(id: RoomId): ReechiResult<List<RoomMember>>
    suspend fun leave(id: RoomId): ReechiResult<Unit>
    fun observeMembers(id: RoomId): Flow<List<RoomMember>>
}

interface GiftRepository {
    suspend fun catalog(): ReechiResult<List<Gift>>
    suspend fun send(
        roomId: RoomId,
        receiverId: UserId,
        giftId: GiftId,
        qty: Int,
    ): ReechiResult<GiftSendResult>
}

interface AuthRepository {
    val isAuthenticated: Flow<Boolean>
    suspend fun signOut(): ReechiResult<Unit>
}

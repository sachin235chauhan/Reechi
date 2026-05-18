package app.reechi.domain.gift

import app.reechi.core.common.DomainResult

data class Gift(
    val id: String,
    val code: String,
    val name: String,
    val costCoins: Int,
    val diamondValue: Int,
    val lottieUrl: String,
    val thumbUrl: String,
    val rarity: Rarity,
)

enum class Rarity { Common, Rare, Epic, Legendary }

data class GiftSendResult(
    val transactionId: String,
    val giftCode: String,
    val lottieUrl: String,
    val durationMs: Long,
    val newCoinsBalance: Long,
)

/** Used by the room presenter to drive the in-flight animation overlay. */
data class GiftFlight(val lottieUrl: String, val durationMs: Long)

fun GiftSendResult.toFlight() = GiftFlight(lottieUrl, durationMs)

interface GiftRepository {
    suspend fun catalog(): DomainResult<List<Gift>>
    suspend fun send(roomId: String, giftCode: String, toUserId: String, qty: Int = 1): DomainResult<GiftSendResult>
}

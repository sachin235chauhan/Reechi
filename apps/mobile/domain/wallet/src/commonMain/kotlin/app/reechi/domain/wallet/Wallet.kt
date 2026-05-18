package app.reechi.domain.wallet

import app.reechi.core.common.DomainResult
import kotlinx.coroutines.flow.Flow

data class WalletBalance(val coins: Long, val diamonds: Long)

data class CoinPack(
    val id: String,
    val coins: Int,
    val bonusCoins: Int,
    val pricePaise: Long,
    val isFeatured: Boolean,
)

data class LedgerEntry(
    val id: Long,
    val deltaCoins: Long,
    val deltaDiamonds: Long,
    val reason: String,
    val createdAtMs: Long,
)

interface WalletRepository {
    fun observeBalance(): Flow<WalletBalance>
    fun observeCoinsBalance(): Flow<Long>
    suspend fun history(cursor: Long? = null, limit: Int = 50): DomainResult<List<LedgerEntry>>

    suspend fun coinPacks(): DomainResult<List<CoinPack>>
    suspend fun createTopUpOrder(packId: String): DomainResult<TopUpOrder>
}

data class TopUpOrder(
    val orderId: String,        // Razorpay order_id
    val amountPaise: Long,
    val keyId: String,          // Razorpay key (public)
    val coinsToCredit: Int,
)

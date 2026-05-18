package com.reechi.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Gift(
    val id: GiftId,
    val name: String,
    val priceCoins: Int,
    val diamondPayout: Int,
    val assetUrl: String,         // Lottie or MP4 URL
    val rarity: GiftRarity,
    val category: String?,
)

@Serializable
@JvmInline
value class GiftId(val value: String)

@Serializable
enum class GiftRarity { COMMON, RARE, EPIC, LEGENDARY }

@Serializable
data class GiftSendResult(
    val txnId: String,
    val newCoinBalance: Long,
    val comboCount: Int,
)

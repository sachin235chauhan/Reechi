package com.reechi.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: UserId,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val bio: String?,
    val language: LanguageCode,
    val region: String?,
    val gender: Gender?,
    val level: Int,
    val xp: Int,
    val isVerified: Boolean,
    val followers: Int = 0,
    val following: Int = 0,
)

@Serializable
@JvmInline
value class UserId(val value: String)

@Serializable
enum class Gender { MALE, FEMALE, OTHER, PREFER_NOT_TO_SAY }

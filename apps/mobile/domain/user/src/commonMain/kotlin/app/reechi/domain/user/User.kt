package app.reechi.domain.user

data class UserSummary(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val level: Int,
    val isCreator: Boolean,
)

data class UserProfile(
    val summary: UserSummary,
    val bio: String?,
    val gender: String?,
    val language: String,
    val countryCode: String,
    val followers: Int,
    val following: Int,
    val totalDiamonds: Long,
)

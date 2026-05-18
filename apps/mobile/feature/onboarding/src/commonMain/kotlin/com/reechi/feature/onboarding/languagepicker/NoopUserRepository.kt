package com.reechi.feature.onboarding.languagepicker

import com.reechi.core.common.ReechiResult
import com.reechi.domain.model.LanguageCode
import com.reechi.domain.model.User
import com.reechi.domain.model.UserId
import com.reechi.domain.repository.UserRepository

/**
 * Placeholder so the skeleton compiles before [data:user] is implemented.
 * Phase 5 deletes this and Koin injects the real `UserRepositoryImpl`.
 */
internal object NoopUserRepository : UserRepository {
    override suspend fun me(): ReechiResult<User> =
        ReechiResult.Failure(com.reechi.core.common.ReechiError.Unauthorized)
    override suspend fun getUser(id: UserId): ReechiResult<User> =
        ReechiResult.Failure(com.reechi.core.common.ReechiError.NotFound)
    override suspend fun updateLanguage(code: LanguageCode): ReechiResult<Unit> =
        ReechiResult.Success(Unit)
    override suspend fun setInterests(interests: List<String>): ReechiResult<Unit> =
        ReechiResult.Success(Unit)
}

package com.reechi.domain.usecase

import com.reechi.core.common.ReechiResult
import com.reechi.domain.model.LanguageCode
import com.reechi.domain.repository.UserRepository

/**
 * Persist user's chosen language during onboarding. Backend-side translates
 * dynamic content; client-side reloads Moko Resources strings.
 */
class SetLanguageUseCase(
    private val users: UserRepository,
) {
    suspend operator fun invoke(code: LanguageCode): ReechiResult<Unit> =
        users.updateLanguage(code)
}

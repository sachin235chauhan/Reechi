package app.reechi.domain.auth

import app.reechi.core.common.DomainResult
import kotlinx.coroutines.flow.Flow

/**
 * Auth flow contract. Phone OTP via Firebase Auth on the client; the
 * resulting Firebase ID token is exchanged for a Reechi JWT pair on the
 * backend. Implementation lands in :data:auth in Phase 4.
 */
interface AuthRepository {
    val state: Flow<AuthState>

    suspend fun requestOtp(phoneE164: String): DomainResult<OtpHandle>
    suspend fun verifyOtp(handle: OtpHandle, code: String): DomainResult<AuthSession>
    suspend fun signInWithGoogleIdToken(idToken: String): DomainResult<AuthSession>
    suspend fun signInWithAppleIdToken(idToken: String): DomainResult<AuthSession>
    suspend fun refresh(): DomainResult<AuthSession>
    suspend fun signOut()
}

sealed interface AuthState {
    data object Anonymous : AuthState
    data class Authed(val userId: String, val username: String) : AuthState
    data class NeedsProfile(val firebaseUid: String) : AuthState
}

data class OtpHandle(val verificationId: String, val phoneE164: String)

data class AuthSession(
    val userId: String,
    val accessToken: String,
    val refreshToken: String,
    val needsProfile: Boolean,
)

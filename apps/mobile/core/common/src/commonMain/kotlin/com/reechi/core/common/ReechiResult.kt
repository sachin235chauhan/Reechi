package com.reechi.core.common

/**
 * Lightweight Result wrapper. We avoid stdlib `Result` because it's unwieldy
 * across coroutine boundaries and incompatible with KMP/iOS in some setups.
 */
sealed interface ReechiResult<out T> {
    data class Success<T>(val data: T) : ReechiResult<T>
    data class Failure(val error: ReechiError) : ReechiResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.data
    fun errorOrNull(): ReechiError? = (this as? Failure)?.error
}

inline fun <T, R> ReechiResult<T>.map(transform: (T) -> R): ReechiResult<R> = when (this) {
    is ReechiResult.Success -> ReechiResult.Success(transform(data))
    is ReechiResult.Failure -> this
}

inline fun <T> ReechiResult<T>.onSuccess(block: (T) -> Unit): ReechiResult<T> {
    if (this is ReechiResult.Success) block(data); return this
}

inline fun <T> ReechiResult<T>.onFailure(block: (ReechiError) -> Unit): ReechiResult<T> {
    if (this is ReechiResult.Failure) block(error); return this
}

sealed class ReechiError(val message: String) {
    object Network : ReechiError("Network unavailable")
    object Unauthorized : ReechiError("Please sign in again")
    object NotFound : ReechiError("Not found")
    object RateLimited : ReechiError("Too many requests, slow down")
    data class Server(val code: Int, val msg: String) : ReechiError(msg)
    data class Unknown(val msg: String) : ReechiError(msg)
}

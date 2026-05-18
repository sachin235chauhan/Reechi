package app.reechi.core.common

/**
 * Domain-level result. We avoid exceptions across module boundaries because
 * exceptions don't compose well in flows and are awkward in iOS interop.
 */
sealed interface DomainResult<out T> {
    data class Ok<T>(val value: T) : DomainResult<T>
    data class Err(val error: DomainError) : DomainResult<Nothing>
}

inline fun <T, R> DomainResult<T>.map(transform: (T) -> R): DomainResult<R> = when (this) {
    is DomainResult.Ok  -> DomainResult.Ok(transform(value))
    is DomainResult.Err -> this
}

inline fun <T> DomainResult<T>.onOk(block: (T) -> Unit): DomainResult<T> = apply {
    if (this is DomainResult.Ok) block(value)
}
inline fun <T> DomainResult<T>.onErr(block: (DomainError) -> Unit): DomainResult<T> = apply {
    if (this is DomainResult.Err) block(error)
}

sealed class DomainError(open val message: String) {
    data class Network(override val message: String = "Network error") : DomainError(message)
    data class Server(val code: Int, override val message: String) : DomainError(message)
    data class Auth(override val message: String = "Authentication required") : DomainError(message)
    data class Rate(val retryAfterSeconds: Int) : DomainError("Slow down")
    data class Validation(val field: String, override val message: String) : DomainError(message)
    data class Unknown(override val message: String = "Something went wrong") : DomainError(message)
}

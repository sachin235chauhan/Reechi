package app.reechi.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Centralised dispatcher provider. Tests inject TestDispatchers; we never
 * reference Dispatchers.IO/Default directly outside this file.
 */
interface AppDispatchers {
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
    val io: CoroutineDispatcher
}

class DefaultAppDispatchers : AppDispatchers {
    override val main: CoroutineDispatcher    = Dispatchers.Main
    override val default: CoroutineDispatcher = Dispatchers.Default
    // Dispatchers.IO is not in commonMain; on iOS we fall back to Default
    // (Native runtime is single-thread-per-coroutine anyway).
    override val io: CoroutineDispatcher      = Dispatchers.Default
}

package app.reechi.core.realtime

import kotlinx.coroutines.flow.Flow

/**
 * Realtime transport abstraction (WebSocket / Socket.IO). Concrete impl
 * lives in :data:realtime once we wire it in Phase 5.
 *
 * Why an interface here: lets us mock realtime in unit tests and swap
 * Socket.IO for raw WebSocket if we drop the socket.io-kotlin dependency.
 */
interface RealtimeClient {
    suspend fun connect(token: String)
    suspend fun disconnect()

    /** Server -> client events for a given namespace. */
    fun events(namespace: String): Flow<RealtimeEvent>

    /** Fire-and-forget emit to the server. */
    suspend fun emit(namespace: String, type: String, payload: String)

    /** Request/response with timeout. Used for join-room ack. */
    suspend fun request(namespace: String, type: String, payload: String, timeoutMs: Long = 5_000): String
}

data class RealtimeEvent(
    val namespace: String,
    val type: String,
    val payload: String,
)

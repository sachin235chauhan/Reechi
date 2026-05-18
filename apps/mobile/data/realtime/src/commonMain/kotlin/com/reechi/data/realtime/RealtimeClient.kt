package com.reechi.data.realtime

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.coroutines.CoroutineContext

/**
 * Single long-lived WebSocket connection to the Reechi gateway. Owns:
 *   - connection lifecycle (connect, reconnect with backoff, disconnect)
 *   - auth handshake (auth.hello -> auth.ok)
 *   - heartbeat ping every 30s
 *   - inbound flow of envelopes (post-auth)
 *
 * Higher-level repositories sit on top of this and translate envelopes
 * into typed events. The client deliberately knows nothing about rooms
 * or chat — its only job is to keep the pipe open.
 */
class RealtimeClient(
    private val httpClient: HttpClient,
    private val urlProvider: () -> String,         // wss://api.reechi.app/ws
    private val tokenProvider: suspend () -> String,
    parentContext: CoroutineContext = SupervisorJob() + Dispatchers.Default,
) {
    private val scope = CoroutineScope(parentContext)
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<WsEnvelope>(extraBufferCapacity = 64)
    val events: SharedFlow<WsEnvelope> = _events.asSharedFlow()

    private var session: WebSocketSession? = null
    private var loop: Job? = null
    private var heartbeat: Job? = null
    private var attempts = 0

    fun start() {
        if (loop?.isActive == true) return
        loop = scope.launch { runReconnectLoop() }
    }

    fun stop() {
        loop?.cancel()
        heartbeat?.cancel()
        scope.launch { runCatching { session?.close() } }
        _state.value = ConnectionState.Disconnected
    }

    suspend fun send(type: String, payload: JsonElement, correlationId: String? = null) {
        val envelope = WsEnvelope(t = type, p = payload, id = correlationId)
        val frame = json.encodeToString(WsEnvelope.serializer(), envelope)
        session?.send(frame) ?: run { Napier.w("send($type) dropped: no session") }
    }

    fun close() {
        stop()
        scope.cancel()
    }

    // ─── Internals ───────────────────────────────────────────

    private suspend fun runReconnectLoop() {
        while (scope.isActive) {
            try {
                connectOnce()
                attempts = 0
            } catch (t: Throwable) {
                Napier.w("WS connection error: ${t.message}", t)
                _state.value = ConnectionState.Disconnected
            }
            if (!scope.isActive) return
            val delayMs = backoffMs(++attempts)
            Napier.d("WS reconnecting in ${delayMs}ms (attempt $attempts)")
            delay(delayMs)
        }
    }

    private suspend fun connectOnce() {
        _state.value = ConnectionState.Connecting
        val url = urlProvider()
        val token = tokenProvider()
        val newSession = httpClient.webSocketSession(urlString = url)
        session = newSession

        // 1. Auth handshake — must complete before we publish events upstream.
        val hello = buildJsonObject { put("jwt", token) }
        newSession.send(json.encodeToString(WsEnvelope.serializer(), WsEnvelope(t = WsTypes.AUTH_HELLO, p = hello)))

        // 2. Read frames; first must be auth.ok or auth.error.
        var authed = false
        for (frame in newSession.incoming) {
            if (frame !is Frame.Text) continue
            val env = parse(frame.readText()) ?: continue
            if (!authed) {
                when (env.t) {
                    WsTypes.AUTH_OK -> {
                        authed = true
                        _state.value = ConnectionState.Connected
                        startHeartbeat()
                    }
                    WsTypes.AUTH_ERROR -> {
                        _state.value = ConnectionState.AuthFailed
                        newSession.close()
                        return
                    }
                    else -> { /* ignore until authed */ }
                }
            } else {
                _events.tryEmit(env)
            }
        }
        // Channel closed
        heartbeat?.cancel()
        _state.value = ConnectionState.Disconnected
    }

    private fun startHeartbeat() {
        heartbeat?.cancel()
        heartbeat = scope.launch {
            while (isActive) {
                delay(HEARTBEAT_MS)
                runCatching {
                    session?.send(json.encodeToString(WsEnvelope.serializer(),
                        WsEnvelope(t = WsTypes.ROOM_HEARTBEAT, p = buildJsonObject {})))
                }
            }
        }
    }

    private fun parse(text: String): WsEnvelope? = runCatching {
        json.decodeFromString(WsEnvelope.serializer(), text)
    }.onFailure { Napier.w("Bad WS envelope: $text") }.getOrNull()

    private fun backoffMs(attempt: Int): Long {
        // 0.5s, 1s, 2s, 4s, ... capped at 30s. Add jitter to avoid thundering herd.
        val base = (500L * (1 shl (attempt.coerceAtMost(6) - 1))).coerceAtMost(30_000L)
        val jitter = (base * 0.2).toLong()
        return base + (0L..jitter).random()
    }

    companion object {
        private const val HEARTBEAT_MS = 30_000L
    }
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Connecting : ConnectionState
    data object Connected : ConnectionState
    data object AuthFailed : ConnectionState
}

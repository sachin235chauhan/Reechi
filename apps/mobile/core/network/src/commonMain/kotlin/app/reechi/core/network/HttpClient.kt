package app.reechi.core.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Single configured Ktor client. Real auth interceptor lands in Phase 4
 * once we have token storage; for now we pass a static AuthTokens supplier.
 */
class ReechiHttpFactory(
    private val baseUrl: String,
    private val tokens: () -> AuthTokens?,
) {
    fun create(): HttpClient = HttpClient {
        expectSuccess = false

        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            })
        }
        install(Logging) { level = LogLevel.INFO }

        defaultRequest {
            url(baseUrl)
            contentType(ContentType.Application.Json)
            tokens()?.access?.let { header("Authorization", "Bearer $it") }
        }
    }
}

data class AuthTokens(val access: String, val refresh: String)

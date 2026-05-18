package com.reechi.data.room

import com.reechi.data.room.dto.JoinRoomRequestDto
import com.reechi.data.room.dto.JoinRoomResponseDto
import com.reechi.data.room.dto.RoomFeedDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Thin REST surface over the NestJS API. Repository wraps these calls in
 * [com.reechi.core.common.ReechiResult] and adds caching.
 */
class RoomApi(
    private val client: HttpClient,
    private val baseUrl: String,
) {
    suspend fun discover(language: String?, category: String?, cursor: String?, limit: Int = 20): RoomFeedDto =
        client.get("$baseUrl/rooms") {
            language?.let { parameter("language", it) }
            category?.let { parameter("category", it) }
            cursor?.let { parameter("cursor", it) }
            parameter("limit", limit)
        }.body()

    suspend fun join(roomId: String, passcode: String?): JoinRoomResponseDto =
        client.post("$baseUrl/rooms/$roomId/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequestDto(passcode = passcode))
        }.body()

    suspend fun leave(roomId: String) {
        client.post("$baseUrl/rooms/$roomId/leave")
    }
}

package com.rdxlabs.stonks.feature.voice.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.voice.data.dto.JoinVoiceCallRequestDto
import com.rdxlabs.stonks.feature.voice.data.dto.VoiceConfigRootDto
import com.rdxlabs.stonks.feature.voice.data.dto.VoiceJoinResponseDto
import com.rdxlabs.stonks.feature.voice.data.dto.VoiceNodeDto
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal class KtorVoiceRemoteDataSource(
    private val client: HttpClient,
) : VoiceRemoteDataSource {
    override suspend fun listVoiceNodes(apiUrl: String): List<VoiceNodeDto> = execute {
        val response = client.get(apiUrl)
        requireSuccess(response)
        decode(response.bodyAsText(), VoiceConfigRootDto.serializer())
            .features?.livekit?.nodes.orEmpty()
    }

    override suspend fun joinVoiceCall(
        apiUrl: String,
        token: String,
        channelId: String,
        node: String?,
    ): VoiceJoinResponseDto = execute {
        val response = client.post(endpoint(apiUrl, "channels", channelId, "join_call")) {
            header("x-session-token", token)
            contentType(ContentType.Application.Json)
            setBody(JoinVoiceCallRequestDto(node = node, forceDisconnect = true))
        }
        requireSuccess(response)
        decode(response.bodyAsText(), VoiceJoinResponseDto.serializer())
    }

    private fun requireSuccess(response: HttpResponse) {
        val status = response.status.value
        if (status in 200..299) return
        throw DataException(
            when (status) {
                401, 403 -> AppError(
                    AppErrorCode.UNAUTHORIZED,
                    "Your session is not authorized for this request.",
                    false
                )

                404 -> AppError(AppErrorCode.NOT_FOUND, "The requested voice channel was not found.", false)
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many requests. Try again shortly.", true)
                in 400..499 -> AppError(AppErrorCode.INVALID_INPUT, "The server rejected the voice request.", false)
                else -> AppError(
                    AppErrorCode.SERVER_FAILURE,
                    "The server could not complete the voice request.",
                    true
                )
            },
        )
    }

    private fun <T> decode(body: String, serializer: KSerializer<T>): T {
        if (body.isBlank()) invalidResponse()
        return try {
            json.decodeFromString(serializer, body)
        } catch (_: SerializationException) {
            invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(
            AppError(
                AppErrorCode.NETWORK_UNAVAILABLE,
                "The voice service is unavailable. Try again.",
                retryable = true,
            ),
        )
    }

    private fun endpoint(apiUrl: String, vararg segments: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(
            AppErrorCode.SERVER_FAILURE,
            "The server returned an invalid voice response.",
            retryable = false,
        ),
    )

    private companion object {
        val json: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
    }
}

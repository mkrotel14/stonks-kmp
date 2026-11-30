package com.rdxlabs.stonks.feature.settings.sync.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.sync.data.dto.FetchSynchronizedSettingsRequestDto
import com.rdxlabs.stonks.feature.settings.sync.data.dto.SynchronizedSettingEntryDto
import com.rdxlabs.stonks.feature.settings.sync.data.mapper.SynchronizedSettingsMapper
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejectionException
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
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
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

internal class KtorSynchronizedSettingsRemoteDataSource(
    private val client: HttpClient,
) : SynchronizedSettingsRemoteDataSource {
    override suspend fun fetch(
        apiUrl: String,
        token: String,
        request: FetchSynchronizedSettingsRequestDto,
    ): Map<String, SynchronizedSettingEntryDto> = execute {
        val response = client.post(endpoint(apiUrl, "sync", "settings", "fetch")) {
            authenticatedJson(token, request)
        }
        requireSuccess(response)
        val responseObject = try {
            json.decodeFromString<JsonObject>(response.bodyAsText())
        } catch (_: SerializationException) {
            invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
        try {
            SynchronizedSettingsMapper.response(responseObject)
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
    }

    override suspend fun set(
        apiUrl: String,
        token: String,
        values: Map<String, String>,
        timestamp: Long?,
    ) {
        execute {
            val response = client.post(endpoint(apiUrl, "sync", "settings", "set")) {
                authenticatedJson(token, values)
                timestamp?.let { url.parameters.append("timestamp", it.toString()) }
            }
            requireSuccess(response)
            val body = response.bodyAsText()
            if (body.isNotBlank()) {
                try {
                    json.parseToJsonElement(body)
                } catch (_: SerializationException) {
                    invalidResponse()
                } catch (_: IllegalArgumentException) {
                    invalidResponse()
                }
            }
        }
    }

    private fun requireSuccess(response: HttpResponse) {
        val status = response.status.value
        if (status in 200..299) return
        if (status == 401 || status == 403) {
            throw SessionRejectionException(
                if (status == 401) SessionRejection.INVALID_SESSION else SessionRejection.PERMISSION_DENIED,
                AppError(AppErrorCode.UNAUTHORIZED, "Your session is not authorized for settings sync.", false),
            )
        }
        throw DataException(
            when (status) {
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many requests. Try again shortly.", true)
                in 400..499 -> AppError(
                    AppErrorCode.INVALID_INPUT,
                    "The server rejected the settings sync request.",
                    false
                )

                else -> AppError(AppErrorCode.SERVER_FAILURE, "The server could not synchronize settings.", true)
            },
        )
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: SessionRejectionException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(
            AppError(
                AppErrorCode.NETWORK_UNAVAILABLE,
                "The settings sync service is unavailable. Try again.",
                true
            )
        )
    }

    private fun endpoint(apiUrl: String, vararg segments: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private inline fun <reified T> HttpRequestBuilder.authenticatedJson(token: String, body: T) {
        header("x-session-token", token)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid settings sync response.", false),
    )

    private companion object {
        val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }
}

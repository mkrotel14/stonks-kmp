package com.rdxlabs.stonks.feature.settings.privacy.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.privacy.data.dto.PrivacyUserDto
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejectionException
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal class KtorPrivacySettingsRemoteDataSource(
    private val client: HttpClient,
) : PrivacySettingsRemoteDataSource {
    override suspend fun fetchCurrentUser(apiUrl: String, token: String): PrivacyUserDto = request {
        client.get(endpoint(apiUrl, "users", "@me")) { sessionToken(token) }
    }

    override suspend fun fetchUser(apiUrl: String, token: String, userId: String): PrivacyUserDto = request {
        client.get(endpoint(apiUrl, "users", userId)) { sessionToken(token) }
    }

    override suspend fun unblockUser(apiUrl: String, token: String, userId: String): PrivacyUserDto = request {
        client.delete(endpoint(apiUrl, "users", userId, "block")) { sessionToken(token) }
    }

    private suspend fun request(block: suspend () -> HttpResponse): PrivacyUserDto = execute {
        val response = block()
        requireSuccess(response)
        try {
            json.decodeFromString(response.bodyAsText())
        } catch (_: SerializationException) {
            invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
    }

    private fun requireSuccess(response: HttpResponse) {
        val status = response.status.value
        if (status in 200..299) return
        if (status == 401 || status == 403) {
            throw SessionRejectionException(
                if (status == 401) SessionRejection.INVALID_SESSION else SessionRejection.PERMISSION_DENIED,
                AppError(AppErrorCode.UNAUTHORIZED, "Your session is not authorized for this privacy request.", false),
            )
        }
        throw DataException(
            when (status) {
                404 -> AppError(AppErrorCode.NOT_FOUND, "The requested user was not found.", false)
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many requests. Try again shortly.", true)
                in 400..499 -> AppError(AppErrorCode.INVALID_INPUT, "The server rejected the privacy request.", false)
                else -> AppError(
                    AppErrorCode.SERVER_FAILURE,
                    "The server could not complete the privacy request.",
                    true
                )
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
                "The privacy service is unavailable. Try again.",
                true
            )
        )
    }

    private fun endpoint(apiUrl: String, vararg segments: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid privacy response.", false),
    )

    private companion object {
        val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }
}

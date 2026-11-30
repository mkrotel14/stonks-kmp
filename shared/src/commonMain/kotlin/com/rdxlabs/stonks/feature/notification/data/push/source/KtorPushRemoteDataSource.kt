package com.rdxlabs.stonks.feature.notification.data.push.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.notification.data.push.dto.PushSubscriptionDto
import com.rdxlabs.stonks.feature.notification.data.push.model.PushRemoteException
import com.rdxlabs.stonks.feature.notification.data.push.model.PushSessionRejection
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
import kotlinx.serialization.json.jsonObject

internal class KtorPushRemoteDataSource(
    private val client: HttpClient,
) : PushRemoteDataSource {
    override suspend fun subscribe(
        apiUrl: String,
        sessionToken: String,
        subscription: PushSubscriptionDto,
    ) {
        request {
            client.post(endpoint(apiUrl, "push", "subscribe")) {
                sessionToken(sessionToken)
                contentType(ContentType.Application.Json)
                setBody(subscription)
            }
        }
    }

    override suspend fun unsubscribe(apiUrl: String, sessionToken: String) {
        request {
            client.post(endpoint(apiUrl, "push", "unsubscribe")) {
                sessionToken(sessionToken)
            }
        }
    }

    private suspend fun request(block: suspend () -> HttpResponse) = execute {
        val response = block()
        requireSuccess(response)
        val body = response.bodyAsText()
        if (body.isNotBlank()) {
            try {
                json.parseToJsonElement(body).jsonObject
            } catch (_: SerializationException) {
                throw invalidResponse()
            } catch (_: IllegalArgumentException) {
                throw invalidResponse()
            }
        }
    }

    private fun requireSuccess(response: HttpResponse) {
        val status = response.status.value
        if (status in 200..299) return
        if (status == 401 || status == 403) {
            val rejection = if (status == 401) {
                PushSessionRejection.INVALID_SESSION
            } else {
                PushSessionRejection.PERMISSION_DENIED
            }
            throw PushRemoteException(
                AppError(AppErrorCode.UNAUTHORIZED, "Your session is not authorized for this push request.", false),
                rejection,
            )
        }
        throw PushRemoteException(
            when (status) {
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many push requests. Try again shortly.", true)
                in 400..499 -> AppError(AppErrorCode.INVALID_INPUT, "The server rejected the push request.", false)
                else -> AppError(AppErrorCode.SERVER_FAILURE, "The server could not complete the push request.", true)
            },
        )
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: PushRemoteException) {
        throw error
    } catch (_: Throwable) {
        throw PushRemoteException(
            AppError(AppErrorCode.NETWORK_UNAVAILABLE, "The push service is unavailable. Try again.", true),
        )
    }

    private fun endpoint(apiUrl: String, vararg segments: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private fun invalidResponse(): PushRemoteException = PushRemoteException(
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid push response.", false),
    )

    private companion object {
        val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }
}

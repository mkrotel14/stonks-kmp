package com.rdxlabs.stonks.feature.settings.session.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.session.data.dto.EditSessionRequestDto
import com.rdxlabs.stonks.feature.settings.session.data.dto.SessionInfoDto
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejectionException
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal class KtorSessionSettingsRemoteDataSource(
    private val client: HttpClient,
) : SessionSettingsRemoteDataSource {
    override suspend fun list(apiUrl: String, token: String): List<SessionInfoDto> = execute {
        val response = client.get(endpoint(apiUrl, "auth", "session", "all")) { sessionToken(token) }
        requireSuccess(response, mfaProtected = false)
        decodeList(response.bodyAsText())
    }

    override suspend fun rename(
        apiUrl: String,
        token: String,
        sessionId: String,
        request: EditSessionRequestDto,
    ): SessionInfoDto = execute {
        val response = client.patch(endpoint(apiUrl, "auth", "session", sessionId)) {
            sessionToken(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        requireSuccess(response, mfaProtected = false)
        decode(response.bodyAsText())
    }

    override suspend fun revoke(apiUrl: String, token: String, sessionId: String, mfaTicket: String) {
        execute {
            requireEmptySuccess(
                client.delete(endpoint(apiUrl, "auth", "session", sessionId)) {
                    sessionToken(token)
                    header(MFA_TICKET_HEADER, mfaTicket)
                },
            )
        }
    }

    override suspend fun revokeAll(apiUrl: String, token: String, revokeSelf: Boolean, mfaTicket: String) {
        execute {
            requireEmptySuccess(
                client.delete(endpoint(apiUrl, "auth", "session", "all")) {
                    sessionToken(token)
                    header(MFA_TICKET_HEADER, mfaTicket)
                    url.parameters.append("revoke_self", revokeSelf.toString())
                },
            )
        }
    }

    private suspend fun requireEmptySuccess(response: HttpResponse) {
        requireSuccess(response, mfaProtected = true)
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

    private fun requireSuccess(response: HttpResponse, mfaProtected: Boolean) {
        val status = response.status.value
        if (status in 200..299) return
        if (status == 401 || status == 403) {
            val rejection = when {
                mfaProtected -> SessionRejection.MFA_AMBIGUOUS
                status == 401 -> SessionRejection.INVALID_SESSION
                else -> SessionRejection.PERMISSION_DENIED
            }
            throw SessionRejectionException(
                rejection,
                AppError(AppErrorCode.UNAUTHORIZED, "The session request is not authorized.", false),
            )
        }
        throw DataException(
            when (status) {
                404 -> AppError(AppErrorCode.NOT_FOUND, "The requested session was not found.", false)
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many requests. Try again shortly.", true)
                in 400..499 -> AppError(AppErrorCode.INVALID_INPUT, "The server rejected the session request.", false)
                else -> AppError(
                    AppErrorCode.SERVER_FAILURE,
                    "The server could not complete the session request.",
                    true
                )
            },
        )
    }

    private fun decodeList(body: String): List<SessionInfoDto> = try {
        json.decodeFromString(ListSerializer(SessionInfoDto.serializer()), body)
    } catch (_: SerializationException) {
        invalidResponse()
    } catch (_: IllegalArgumentException) {
        invalidResponse()
    }

    private fun decode(body: String): SessionInfoDto = try {
        json.decodeFromString(body)
    } catch (_: SerializationException) {
        invalidResponse()
    } catch (_: IllegalArgumentException) {
        invalidResponse()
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
            AppError(AppErrorCode.NETWORK_UNAVAILABLE, "The session service is unavailable. Try again.", true),
        )
    }

    private fun endpoint(apiUrl: String, vararg segments: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid session response.", false),
    )

    private companion object {
        const val MFA_TICKET_HEADER: String = "x-mfa-ticket"
        val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }
}

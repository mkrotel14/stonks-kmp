package com.rdxlabs.stonks.feature.settings.profile.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.profile.data.dto.AutumnUploadResponseDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDetailsDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfilePatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileUserDto
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal class KtorProfileRemoteDataSource(
    private val client: HttpClient,
) : ProfileRemoteDataSource {
    override suspend fun fetchUser(apiUrl: String, token: String, target: String): ProfileUserDto =
        response(ProfileUserDto.serializer()) {
            client.get(endpoint(apiUrl, "users", target)) { sessionToken(token) }
        }

    override suspend fun fetchProfile(apiUrl: String, token: String, target: String): ProfileDetailsDto =
        response(ProfileDetailsDto.serializer()) {
            client.get(endpoint(apiUrl, "users", target, "profile")) { sessionToken(token) }
        }

    override suspend fun patchProfile(
        apiUrl: String,
        token: String,
        target: String,
        patch: ProfilePatchDto,
    ): ProfileUserDto = response(ProfileUserDto.serializer()) {
        client.patch(endpoint(apiUrl, "users", target)) {
            sessionToken(token)
            contentType(ContentType.Application.Json)
            setBody(patch)
        }
    }

    override suspend fun uploadImage(
        autumnUrl: String,
        token: String,
        tag: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
    ): String = response(AutumnUploadResponseDto.serializer()) {
        client.post(endpoint(autumnUrl, tag)) {
            sessionToken(token)
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            key = "file",
                            value = bytes,
                            headers = Headers.build {
                                append(HttpHeaders.ContentType, contentType)
                                append(HttpHeaders.ContentDisposition, "filename=\"${escapeQuoted(fileName)}\"")
                            },
                        )
                    },
                ),
            )
        }
    }.id.takeIf(String::isNotBlank) ?: invalidResponse("upload")

    private suspend fun <T> response(serializer: KSerializer<T>, request: suspend () -> HttpResponse): T = execute {
        val response = request()
        requireSuccess(response)
        try {
            json.decodeFromString(serializer, response.bodyAsText())
        } catch (_: SerializationException) {
            invalidResponse("profile")
        } catch (_: IllegalArgumentException) {
            invalidResponse("profile")
        }
    }

    private suspend fun requireSuccess(response: HttpResponse) {
        if (response.status.value in 200..299) return
        if (response.status == HttpStatusCode.Unauthorized) {
            throw ProfileHttpException(
                AppError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.", false),
                ProfileAuthorizationFailure.INVALID_SESSION,
            )
        }
        if (response.status == HttpStatusCode.Forbidden) {
            throw ProfileHttpException(
                AppError(AppErrorCode.UNAUTHORIZED, "You do not have permission to access this profile.", false),
                ProfileAuthorizationFailure.PERMISSION_DENIED,
            )
        }
        val error = when {
            response.status == HttpStatusCode.NotFound -> AppError(
                AppErrorCode.NOT_FOUND,
                "The requested profile was not found.",
                false,
            )

            response.status == HttpStatusCode.TooManyRequests -> AppError(
                AppErrorCode.RATE_LIMITED,
                "Profile requests are temporarily rate limited.",
                true,
            )

            response.status.value in 400..499 -> AppError(
                AppErrorCode.INVALID_INPUT,
                "The profile changes were not accepted by the server.",
                false,
            )

            else -> AppError(
                AppErrorCode.SERVER_FAILURE,
                "The profile service could not complete the request.",
                true,
            )
        }
        throw DataException(error)
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (error: ProfileHttpException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(
            AppError(AppErrorCode.NETWORK_UNAVAILABLE, "The profile service is unavailable. Try again.", true),
        )
    }

    private fun endpoint(baseUrl: String, vararg segments: String): String = URLBuilder(baseUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private fun escapeQuoted(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun invalidResponse(kind: String): Nothing = throw DataException(
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid $kind response.", false),
    )

    private companion object {
        val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }
}

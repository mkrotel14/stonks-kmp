package com.rdxlabs.stonks.feature.authentication.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.data.dto.AuthenticatedUserDto
import com.rdxlabs.stonks.feature.authentication.data.dto.AuthenticationErrorDto
import com.rdxlabs.stonks.feature.authentication.data.dto.LoginResponseDto
import com.rdxlabs.stonks.feature.authentication.data.dto.OnboardingRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.OnboardingStatusDto
import com.rdxlabs.stonks.feature.authentication.data.mapper.AccountRequestMapper
import com.rdxlabs.stonks.feature.authentication.data.mapper.AuthenticatedUserMapper
import com.rdxlabs.stonks.feature.authentication.data.mapper.AuthenticationErrorMapper
import com.rdxlabs.stonks.feature.authentication.data.mapper.LoginRequestMapper
import com.rdxlabs.stonks.feature.authentication.data.mapper.LoginResponseMapper
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal class KtorAuthenticationRemoteDataSource(
    private val client: HttpClient,
    private val clientName: String,
) : AuthenticationRemoteDataSource {
    override suspend fun signUp(apiUrl: String, registration: AccountRegistration) {
        emptyOperation(AuthenticationRemoteOperation.CREATE_ACCOUNT) {
            client.post(endpoint(apiUrl, "/auth/account/create")) {
                jsonBody(AccountRequestMapper.fromRegistration(registration))
            }
        }
    }

    override suspend fun resendVerification(apiUrl: String, request: AccountEmailRequest) {
        emailOperation(
            apiUrl = apiUrl,
            path = "/auth/account/reverify",
            request = request,
            operation = AuthenticationRemoteOperation.RESEND_VERIFICATION,
        )
    }

    override suspend fun verifyEmail(apiUrl: String, code: String) {
        emptyOperation(AuthenticationRemoteOperation.VERIFY_EMAIL) {
            client.post(verificationEndpoint(apiUrl, code))
        }
    }

    override suspend fun requestPasswordReset(apiUrl: String, request: AccountEmailRequest) {
        emailOperation(
            apiUrl = apiUrl,
            path = "/auth/account/reset_password",
            request = request,
            operation = AuthenticationRemoteOperation.REQUEST_PASSWORD_RESET,
        )
    }

    override suspend fun confirmPasswordReset(apiUrl: String, confirmation: PasswordResetConfirmation) {
        emptyOperation(AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET) {
            client.patch(endpoint(apiUrl, "/auth/account/reset_password")) {
                jsonBody(AccountRequestMapper.fromPasswordReset(confirmation))
            }
        }
    }

    override suspend fun login(apiUrl: String, credentials: EmailPasswordLogin): RemoteLoginResult =
        execute {
            val response = client.post(endpoint(apiUrl, "/auth/session/login")) {
                jsonBody(LoginRequestMapper.fromCredentials(credentials, clientName))
            }
            requireSuccess(response, AuthenticationRemoteOperation.LOGIN)
            LoginResponseMapper.toModel(decode(response, LoginResponseDto.serializer()))
        }

    override suspend fun completeMfa(apiUrl: String, submission: MfaSubmission): RemoteLoginResult =
        execute {
            val response = client.post(endpoint(apiUrl, "/auth/session/login")) {
                jsonBody(LoginRequestMapper.fromMfa(submission, clientName))
            }
            requireSuccess(response, AuthenticationRemoteOperation.LOGIN)
            LoginResponseMapper.toModel(decode(response, LoginResponseDto.serializer()))
        }

    override suspend fun resolveSession(apiUrl: String, token: String): AuthenticationSession = execute {
        val onboardingResponse = client.get(endpoint(apiUrl, "/onboard/hello")) {
            sessionToken(token)
        }
        requireSuccess(onboardingResponse, AuthenticationRemoteOperation.RESTORE_SESSION)
        val onboarding = decode(onboardingResponse, OnboardingStatusDto.serializer()).onboarding
        if (onboarding) {
            AuthenticationSession.Onboarding
        } else {
            val userResponse = client.get(endpoint(apiUrl, "/users/@me")) {
                sessionToken(token)
            }
            requireSuccess(userResponse, AuthenticationRemoteOperation.RESTORE_SESSION)
            AuthenticationSession.Authenticated(
                AuthenticatedUserMapper.toDomain(decode(userResponse, AuthenticatedUserDto.serializer())),
            )
        }
    }

    override suspend fun completeOnboarding(
        apiUrl: String,
        token: String,
        username: String,
    ): AuthenticationSession.Authenticated = execute {
        val response = client.post(endpoint(apiUrl, "/onboard/complete")) {
            sessionToken(token)
            jsonBody(OnboardingRequestDto(username))
        }
        requireSuccess(response, AuthenticationRemoteOperation.COMPLETE_ONBOARDING)
        AuthenticationSession.Authenticated(
            AuthenticatedUserMapper.toDomain(decode(response, AuthenticatedUserDto.serializer())),
        )
    }

    override suspend fun logout(apiUrl: String, token: String) {
        execute {
            val response = client.post(endpoint(apiUrl, "/auth/session/logout")) {
                sessionToken(token)
            }
            if (response.status.value !in 200..299 && response.status != HttpStatusCode.Unauthorized) {
                requireSuccess(response, AuthenticationRemoteOperation.LOGOUT)
            }
        }
    }

    private suspend fun emailOperation(
        apiUrl: String,
        path: String,
        request: AccountEmailRequest,
        operation: AuthenticationRemoteOperation,
    ) {
        emptyOperation(operation) {
            client.post(endpoint(apiUrl, path)) {
                jsonBody(AccountRequestMapper.fromEmailRequest(request))
            }
        }
    }

    private suspend fun emptyOperation(
        operation: AuthenticationRemoteOperation,
        request: suspend () -> HttpResponse,
    ) {
        execute { requireSuccess(request(), operation) }
    }

    private suspend fun requireSuccess(response: HttpResponse, operation: AuthenticationRemoteOperation) {
        if (response.status.value in 200..299) return
        val error = runCatching {
            json.decodeFromString(AuthenticationErrorDto.serializer(), response.bodyAsText())
        }.getOrNull()
        throw DataException(AuthenticationErrorMapper.toError(operation, response.status, error))
    }

    private suspend fun <T> decode(response: HttpResponse, serializer: KSerializer<T>): T = try {
        json.decodeFromString(serializer, response.bodyAsText())
    } catch (_: SerializationException) {
        invalidResponse()
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(unavailable())
    }

    private fun verificationEndpoint(apiUrl: String, code: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(listOf("auth", "account", "verify", code), encodeSlash = true)
    }.buildString()

    private fun endpoint(apiUrl: String, path: String): String = "${apiUrl.trimEnd('/')}$path"

    private fun io.ktor.client.request.HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private inline fun <reified T> io.ktor.client.request.HttpRequestBuilder.jsonBody(body: T) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(
            AppErrorCode.SERVER_FAILURE,
            "The server returned an invalid authentication response.",
            retryable = false,
        ),
    )

    private fun unavailable(): AppError = AppError(
        AppErrorCode.NETWORK_UNAVAILABLE,
        "The server is unavailable. Try again.",
        retryable = true,
    )

    private companion object {
        val json: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
    }
}

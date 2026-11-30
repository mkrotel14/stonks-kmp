package com.rdxlabs.stonks.feature.authentication.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class KtorAccountLifecycleRemoteDataSourceTest {
    private val apiUrl = "https://chat.example.com/api"

    @Test
    fun callsEveryAccountLifecycleEndpointWithTheExpectedMethod() = runTest {
        var requestIndex = 0
        val expected = listOf(
            HttpMethod.Post to "/api/auth/account/create",
            HttpMethod.Post to "/api/auth/account/reverify",
            HttpMethod.Post to "/api/auth/account/reset_password",
            HttpMethod.Patch to "/api/auth/account/reset_password",
        )
        val engine = MockEngine { request ->
            val (method, path) = expected[requestIndex++]
            assertEquals(method, request.method)
            assertEquals(path, request.url.encodedPath)
            respond("", HttpStatusCode.NoContent)
        }
        val source = dataSource(engine)

        source.signUp(apiUrl, AccountRegistration("user@example.com", "password", "invite", "captcha"))
        source.resendVerification(apiUrl, AccountEmailRequest("user@example.com", "captcha"))
        source.requestPasswordReset(apiUrl, AccountEmailRequest("user@example.com", "captcha"))
        source.confirmPasswordReset(apiUrl, PasswordResetConfirmation("token", "password", true))

        assertEquals(expected.size, requestIndex)
    }

    @Test
    fun verificationCodeIsEncodedAsExactlyOnePathSegment() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals(
                "/api/auth/account/verify/code%2Fwith%20%3F%23%25%20parts",
                request.url.encodedPath,
            )
            respond("", HttpStatusCode.NoContent)
        }

        dataSource(engine).verifyEmail(apiUrl, "code/with ?#% parts")
    }

    @Test
    fun mapsKnownBackendTypesPerOperation() = runTest {
        suspend fun failure(
            type: String,
            status: HttpStatusCode = HttpStatusCode.BadRequest,
            action: suspend (KtorAuthenticationRemoteDataSource) -> Unit,
        ): DataException {
            val engine = MockEngine {
                respondJson("""{"type":"$type","message":"unsafe backend detail"}""", status)
            }
            return assertFailsWith { action(dataSource(engine)) }
        }

        assertEquals(
            AppErrorCode.INVITE_REQUIRED,
            failure("MissingInvite") { it.signUp(apiUrl, AccountRegistration("a@b.co", "password")) }.error.code,
        )
        assertEquals(
            AppErrorCode.INVALID_INVITE,
            failure("InvalidInvite") { it.signUp(apiUrl, AccountRegistration("a@b.co", "password")) }.error.code,
        )
        assertEquals(
            AppErrorCode.CAPTCHA_FAILED,
            failure("CaptchaFailed") { it.requestPasswordReset(apiUrl, AccountEmailRequest("a@b.co")) }.error.code,
        )
        assertEquals(
            AppErrorCode.COMPROMISED_PASSWORD,
            failure("CompromisedPassword") {
                it.confirmPasswordReset(apiUrl, PasswordResetConfirmation("token", "password", true))
            }.error.code,
        )
        assertEquals(
            AppErrorCode.INVALID_VERIFICATION_CODE,
            failure("InvalidToken", HttpStatusCode.Unauthorized) { it.verifyEmail(apiUrl, "code") }.error.code,
        )
        assertEquals(
            AppErrorCode.INVALID_PASSWORD_RESET_TOKEN,
            failure("InvalidToken", HttpStatusCode.Unauthorized) {
                it.confirmPasswordReset(apiUrl, PasswordResetConfirmation("token", "password", false))
            }.error.code,
        )
        assertEquals(
            AppErrorCode.USERNAME_TAKEN,
            failure("UsernameTaken") { it.completeOnboarding(apiUrl, "session", "name") }.error.code,
        )
    }

    @Test
    fun unknownBackendDetailsAreNotExposed() = runTest {
        val engine = MockEngine {
            respondJson(
                """{"type":"FutureError","message":"database shard secret"}""",
                HttpStatusCode.BadRequest,
            )
        }

        val failure = assertFailsWith<DataException> {
            dataSource(engine).signUp(apiUrl, AccountRegistration("user@example.com", "password"))
        }

        assertEquals(AppErrorCode.INVALID_INPUT, failure.error.code)
        assertFalse(failure.error.message.contains("database shard secret"))
    }

    @Test
    fun malformedSuccessfulStructuredResponseIsServerFailure() = runTest {
        val engine = MockEngine { respondJson("not-json", HttpStatusCode.OK) }

        val failure = assertFailsWith<DataException> {
            dataSource(engine).login(apiUrl, EmailPasswordLogin("user@example.com", "password"))
        }

        assertEquals(AppErrorCode.SERVER_FAILURE, failure.error.code)
        assertFalse(failure.error.retryable)
    }

    @Test
    fun rateLimitsAreTypedAndRetryable() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.TooManyRequests) }

        val failure = assertFailsWith<DataException> {
            dataSource(engine).resendVerification(apiUrl, AccountEmailRequest("user@example.com"))
        }

        assertEquals(AppErrorCode.RATE_LIMITED, failure.error.code)
        assertEquals(true, failure.error.retryable)
    }

    @Test
    fun cancellationIsNeverMappedToANetworkFailure() = runTest {
        val engine = MockEngine { throw CancellationException("cancelled") }

        assertFailsWith<CancellationException> {
            dataSource(engine).requestPasswordReset(apiUrl, AccountEmailRequest("user@example.com"))
        }
    }

    private fun dataSource(engine: MockEngine): KtorAuthenticationRemoteDataSource =
        KtorAuthenticationRemoteDataSource(
            client = HttpClient(engine) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
            },
            clientName = "Stonks Test",
        )
}

private fun io.ktor.client.engine.mock.MockRequestHandleScope.respondJson(
    content: String,
    status: HttpStatusCode,
) = respond(
    content = content,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

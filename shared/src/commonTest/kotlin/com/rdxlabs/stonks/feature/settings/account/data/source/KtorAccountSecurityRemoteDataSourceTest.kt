package com.rdxlabs.stonks.feature.settings.account.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeEmailRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangePasswordRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeUsernameRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ConfirmAccountDeletionRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaVerificationDto
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRejection
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRemoteException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class KtorAccountSecurityRemoteDataSourceTest {
    @Test
    fun everyEndpointUsesTheVerifiedMethodPathHeadersAndBody() = runTest {
        val expected = listOf(
            Expected(
                HttpMethod.Get,
                "/api/auth/account",
                response = """{"_id":"account1","email":"user@example.com"}"""
            ),
            Expected(HttpMethod.Get, "/api/auth/mfa", response = """{"totp_mfa":true,"recovery_active":true}"""),
            Expected(HttpMethod.Get, "/api/auth/mfa/methods", response = """["Totp","Recovery"]"""),
            Expected(HttpMethod.Put, "/api/auth/mfa/ticket", """{"password":"password1"}""", response = ticketJson),
            Expected(HttpMethod.Post, "/api/auth/mfa/recovery", ticket = true, response = codesJson),
            Expected(HttpMethod.Patch, "/api/auth/mfa/recovery", ticket = true, response = codesJson),
            Expected(
                HttpMethod.Post,
                "/api/auth/mfa/totp",
                ticket = true,
                response = """{"secret":"JBSWY3DPEHPK3PXP"}"""
            ),
            Expected(HttpMethod.Put, "/api/auth/mfa/totp", """{"totp_code":"123456"}"""),
            Expected(HttpMethod.Delete, "/api/auth/mfa/totp", ticket = true),
            Expected(HttpMethod.Patch, "/api/users/@me/username", """{"username":"Trader","password":"password1"}"""),
            Expected(
                HttpMethod.Patch,
                "/api/auth/account/change/email",
                """{"email":"new@example.com","current_password":"password1"}"""
            ),
            Expected(
                HttpMethod.Patch,
                "/api/auth/account/change/email",
                """{"email":"new@example.com","current_password":"password1"}""",
                ticket = true
            ),
            Expected(
                HttpMethod.Patch,
                "/api/auth/account/change/password",
                """{"password":"password2","current_password":"password1"}"""
            ),
            Expected(
                HttpMethod.Patch,
                "/api/auth/account/change/password",
                """{"password":"password2","current_password":"password1"}""",
                ticket = true
            ),
            Expected(HttpMethod.Post, "/api/auth/account/disable", ticket = true),
            Expected(HttpMethod.Post, "/api/auth/account/delete", ticket = true),
            Expected(
                HttpMethod.Put,
                "/api/auth/account/delete",
                """{"token":"0123456789abcdefghijklmnopqrstuv"}""",
                session = false,
            ),
        )
        var index = 0
        val engine = MockEngine { request ->
            val item = expected[index++]
            assertEquals(item.method, request.method)
            assertEquals(item.path, request.url.encodedPath)
            if (item.session) assertEquals(sessionToken, request.headers["x-session-token"])
            else assertNull(request.headers["x-session-token"])
            if (item.ticket) assertEquals(mfaTicket, request.headers["x-mfa-ticket"])
            else assertNull(request.headers["x-mfa-ticket"])
            if (item.body == null) {
                assertEquals("", request.bodyText())
                assertNull(request.headers[HttpHeaders.ContentType])
            } else {
                assertEquals(ContentType.Application.Json, request.body.contentType)
                assertEquals(Json.parseToJsonElement(item.body), Json.parseToJsonElement(request.bodyText()))
            }
            respondJson(item.response)
        }
        val source = source(engine)

        source.getAccountInfo(apiUrl, sessionToken)
        source.getMfaStatus(apiUrl, sessionToken)
        source.getMfaMethods(apiUrl, sessionToken)
        source.acquireMfaTicket(apiUrl, sessionToken, MfaVerificationDto(password = "password1"))
        source.viewRecoveryCodes(apiUrl, sessionToken, mfaTicket)
        source.regenerateRecoveryCodes(apiUrl, sessionToken, mfaTicket)
        source.generateTotpSecret(apiUrl, sessionToken, mfaTicket)
        source.enableTotp(apiUrl, sessionToken, MfaVerificationDto(totpCode = "123456"))
        source.disableTotp(apiUrl, sessionToken, mfaTicket)
        source.changeUsername(apiUrl, sessionToken, ChangeUsernameRequestDto("Trader", "password1"))
        source.changeEmail(apiUrl, sessionToken, ChangeEmailRequestDto("new@example.com", "password1"), null)
        source.changeEmail(apiUrl, sessionToken, ChangeEmailRequestDto("new@example.com", "password1"), mfaTicket)
        source.changePassword(apiUrl, sessionToken, ChangePasswordRequestDto("password2", "password1"), null)
        source.changePassword(apiUrl, sessionToken, ChangePasswordRequestDto("password2", "password1"), mfaTicket)
        source.disableAccount(apiUrl, sessionToken, mfaTicket)
        source.requestAccountDeletion(apiUrl, sessionToken, mfaTicket)
        source.confirmAccountDeletion(
            apiUrl,
            ConfirmAccountDeletionRequestDto("0123456789abcdefghijklmnopqrstuv"),
        )

        assertEquals(expected.size, index)
    }

    @Test
    fun classifiesOnlyExplicitSessionErrorsAsSessionRejections() = runTest {
        suspend fun failure(body: String, ticket: Boolean): AccountSecurityRemoteException {
            val source = source(MockEngine { respondJson(body, HttpStatusCode.Unauthorized) })
            return assertFailsWith {
                if (ticket) source.disableTotp(apiUrl, sessionToken, mfaTicket)
                else source.enableTotp(apiUrl, sessionToken, MfaVerificationDto(totpCode = "123456"))
            }
        }

        assertEquals(AccountSecurityRejection.SESSION, failure("""{"type":"InvalidSession"}""", true).rejection)
        assertEquals(AccountSecurityRejection.SESSION, failure("""{"type":"NotAuthenticated"}""", false).rejection)
        assertEquals(AccountSecurityRejection.MFA_TICKET, failure("""{"type":"InvalidToken"}""", true).rejection)
        assertEquals(AccountSecurityRejection.MFA_VERIFICATION, failure("""{"type":"InvalidToken"}""", false).rejection)
        assertEquals(
            AccountSecurityRejection.MFA_VERIFICATION,
            failure("""{"type":"InvalidCredentials"}""", true).rejection
        )
        assertEquals(AccountSecurityRejection.OTHER, failure("", true).rejection)
    }

    @Test
    fun mapsSafeErrorsRejectsMalformedResponsesAndPreservesCancellation() = runTest {
        val rateLimited = assertFailsWith<AccountSecurityRemoteException> {
            source(MockEngine { respond("backend detail", HttpStatusCode.TooManyRequests) })
                .getMfaMethods(apiUrl, sessionToken)
        }
        assertEquals(AppErrorCode.RATE_LIMITED, rateLimited.error.code)
        assertEquals(true, rateLimited.error.retryable)

        val malformed = assertFailsWith<AccountSecurityRemoteException> {
            source(MockEngine { respondJson("{}") }).getAccountInfo(apiUrl, sessionToken)
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, malformed.error.code)

        assertFailsWith<CancellationException> {
            source(MockEngine { throw CancellationException("cancelled") }).getMfaStatus(apiUrl, sessionToken)
        }

        val unavailable = assertFailsWith<AccountSecurityRemoteException> {
            source(MockEngine { error("network internals") }).getMfaStatus(apiUrl, sessionToken)
        }
        assertEquals(AppErrorCode.NETWORK_UNAVAILABLE, unavailable.error.code)
        assertEquals("The server is unavailable. Try again.", unavailable.error.message)
    }

    @Test
    fun cancellationWhileReadingAnErrorBodyIsNotConvertedToAnHttpFailure() = runTest {
        val engine = MockEngine {
            val body = ByteChannel().apply { cancel(CancellationException("body cancelled")) }
            respond(
                content = body,
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        assertFailsWith<CancellationException> {
            source(engine).getMfaStatus(apiUrl, sessionToken)
        }
    }

    private fun source(engine: MockEngine): KtorAccountSecurityRemoteDataSource =
        KtorAccountSecurityRemoteDataSource(
            HttpClient(engine) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
            },
        )

    private data class Expected(
        val method: HttpMethod,
        val path: String,
        val body: String? = null,
        val ticket: Boolean = false,
        val response: String = "",
        val session: Boolean = true,
    )

    private companion object {
        const val apiUrl = "https://chat.example.com/api"
        const val sessionToken = "session-secret"
        const val mfaTicket = "mfa-secret"
        const val ticketJson =
            """{"_id":"ticket1","account_id":"account1","token":"mfa-secret","validated":true,"authorised":false,"last_totp_code":null}"""
        const val codesJson = """["12345-67890","abcde-fghjk"]"""
    }
}

private fun MockRequestHandleScope.respondJson(
    content: String,
    status: HttpStatusCode = if (content.isEmpty()) HttpStatusCode.NoContent else HttpStatusCode.OK,
) = respond(
    content = content,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

private suspend fun HttpRequestData.bodyText(): String = when (val content = body) {
    is TextContent -> content.text
    is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
    is OutgoingContent.NoContent -> ""
    else -> error("Unexpected request body ${content::class}")
}

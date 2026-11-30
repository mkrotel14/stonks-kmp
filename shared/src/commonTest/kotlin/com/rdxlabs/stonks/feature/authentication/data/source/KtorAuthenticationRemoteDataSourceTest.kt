package com.rdxlabs.stonks.feature.authentication.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class KtorAuthenticationRemoteDataSourceTest {
    @Test
    fun decodesMfaChallengesFromTheLoginEndpoint() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/api/auth/session/login", request.url.encodedPath)
            respondJson("""{"result":"MFA","ticket":"ticket","allowed_methods":["Totp"]}""")
        }

        val result = dataSource(engine).login(
            "https://chat.example.com/api",
            EmailPasswordLogin("user@example.com", "password"),
        )

        assertEquals("ticket", assertIs<RemoteLoginResult.MfaRequired>(result).challenge.ticket)
    }

    @Test
    fun resolvesAuthenticatedSessionsThroughOnboardingAndUserChecks() = runTest {
        var requestCount = 0
        val engine = MockEngine { request ->
            assertEquals("secret-token", request.headers["x-session-token"])
            when (requestCount++) {
                0 -> respondJson("""{"onboarding":false}""")
                else -> respondJson("""{"_id":"user-id","username":"Stonks User"}""")
            }
        }

        val session = dataSource(engine).resolveSession("https://chat.example.com/api", "secret-token")

        assertEquals("user-id", assertIs<AuthenticationSession.Authenticated>(session).user.id)
    }

    @Test
    fun mapsUnauthorizedResponsesToTypedFailures() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.Unauthorized) }

        val failure = assertFailsWith<DataException> {
            dataSource(engine).login(
                "https://chat.example.com/api",
                EmailPasswordLogin("user@example.com", "password"),
            )
        }

        assertEquals(AppErrorCode.UNAUTHORIZED, failure.error.code)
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

private fun io.ktor.client.engine.mock.MockRequestHandleScope.respondJson(content: String) = respond(
    content = content,
    status = HttpStatusCode.OK,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

package com.rdxlabs.stonks.feature.settings.session.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.session.data.dto.EditSessionRequestDto
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejectionException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KtorSessionSettingsRemoteDataSourceTest {
    @Test
    fun operationsUseVerifiedRoutesAndPayloads() = runTest {
        var call = 0
        val source = source(MockEngine { request ->
            assertEquals("token", request.headers["x-session-token"])
            when (call++) {
                0 -> {
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/api/auth/session/all", request.url.encodedPath)
                    respondJson("""[{"_id":"one","name":"Laptop"}]""")
                }

                1 -> {
                    assertEquals(HttpMethod.Patch, request.method)
                    assertEquals("/api/auth/session/one", request.url.encodedPath)
                    assertEquals(
                        Json.parseToJsonElement("""{"friendly_name":"Renamed"}"""),
                        Json.parseToJsonElement(request.bodyText())
                    )
                    respondJson("""{"_id":"one","name":"Renamed"}""")
                }

                2 -> {
                    assertEquals(HttpMethod.Delete, request.method)
                    assertEquals("/api/auth/session/one", request.url.encodedPath)
                    assertEquals("ticket", request.headers["x-mfa-ticket"])
                    respondJson("", HttpStatusCode.NoContent)
                }

                else -> {
                    assertEquals(HttpMethod.Delete, request.method)
                    assertEquals("/api/auth/session/all", request.url.encodedPath)
                    assertEquals("revoke_self=true", request.url.encodedQuery)
                    assertEquals("ticket", request.headers["x-mfa-ticket"])
                    respondJson("", HttpStatusCode.NoContent)
                }
            }
        })

        assertEquals("one", source.list(API, "token").single().id)
        assertEquals("Renamed", source.rename(API, "token", "one", EditSessionRequestDto("Renamed")).name)
        source.revoke(API, "token", "one", "ticket")
        source.revokeAll(API, "token", true, "ticket")
        assertEquals(4, call)
    }

    @Test
    fun malformedSuccessIsTyped() = runTest {
        val malformed = assertFailsWith<DataException> {
            source(MockEngine { respondJson("""{"unexpected":true}""") })
                .list(API, "token")
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, malformed.error.code)
    }

    @Test
    fun nonMfa401IsInvalidSessionAnd403IsPermissionDenied() = runTest {
        val invalid = assertFailsWith<SessionRejectionException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.Unauthorized) }).list(API, "token")
        }
        assertEquals(SessionRejection.INVALID_SESSION, invalid.rejection)

        val denied = assertFailsWith<SessionRejectionException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.Forbidden) })
                .rename(API, "token", "one", EditSessionRequestDto("name"))
        }
        assertEquals(SessionRejection.PERMISSION_DENIED, denied.rejection)
    }

    @Test
    fun mfaRevoke401And403AreBothAmbiguous() = runTest {
        val revoke = assertFailsWith<SessionRejectionException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.Unauthorized) })
                .revoke(API, "token", "one", "bad")
        }
        assertEquals(SessionRejection.MFA_AMBIGUOUS, revoke.rejection)

        val revokeAll = assertFailsWith<SessionRejectionException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.Forbidden) })
                .revokeAll(API, "token", true, "bad")
        }
        assertEquals(SessionRejection.MFA_AMBIGUOUS, revokeAll.rejection)
    }

    private fun source(engine: MockEngine): KtorSessionSettingsRemoteDataSource = KtorSessionSettingsRemoteDataSource(
        HttpClient(engine) { install(ContentNegotiation) { json() } },
    )

    private companion object {
        const val API: String = "https://chat.example/api"
    }
}

private fun io.ktor.client.request.HttpRequestData.bodyText(): String = when (val content = body) {
    is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
    is OutgoingContent.ReadChannelContent -> error("Unexpected channel body")
    is OutgoingContent.WriteChannelContent -> error("Unexpected write body")
    is OutgoingContent.NoContent -> ""
    is io.ktor.http.content.TextContent -> content.text
    is OutgoingContent.ProtocolUpgrade -> error("Unexpected upgraded body")
    else -> error("Unexpected body type: ${content::class}")
}

private fun io.ktor.client.engine.mock.MockRequestHandleScope.respondJson(
    body: String,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(body, status, headersOf("Content-Type", ContentType.Application.Json.toString()))

package com.rdxlabs.stonks.feature.settings.sync.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.sync.data.dto.FetchSynchronizedSettingsRequestDto
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejectionException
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

class KtorSynchronizedSettingsRemoteDataSourceTest {
    @Test
    fun fetchAndSetUseVerifiedRoutesBodiesAndTimestamp() = runTest {
        var call = 0
        val source = source(MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("token", request.headers["x-session-token"])
            assertEquals(ContentType.Application.Json, request.body.contentType)
            when (call++) {
                0 -> {
                    assertEquals("/api/sync/settings/fetch", request.url.encodedPath)
                    assertEquals(
                        Json.parseToJsonElement("""{"keys":["appearance"]}"""),
                        Json.parseToJsonElement(request.bodyText())
                    )
                    respondJson("""{"appearance":[42,"opaque"]}""")
                }

                1 -> {
                    assertEquals("/api/sync/settings/set", request.url.encodedPath)
                    assertEquals("timestamp=123", request.url.encodedQuery)
                    assertEquals(
                        Json.parseToJsonElement("""{"appearance":"opaque"}"""),
                        Json.parseToJsonElement(request.bodyText())
                    )
                    respondJson("", HttpStatusCode.NoContent)
                }

                else -> {
                    assertEquals("/api/sync/settings/set", request.url.encodedPath)
                    assertEquals("", request.url.encodedQuery)
                    respondJson("", HttpStatusCode.NoContent)
                }
            }
        })

        assertEquals(
            "opaque",
            source.fetch(API, "token", FetchSynchronizedSettingsRequestDto(listOf("appearance")))
                .getValue("appearance").value
        )
        source.set(API, "token", mapOf("appearance" to "opaque"), 123)
        source.set(API, "token", emptyMap(), null)
        assertEquals(3, call)
    }

    @Test
    fun malformedTuplesAndHttpFailuresAreTyped() = runTest {
        val malformed = assertFailsWith<DataException> {
            source(MockEngine { respondJson("""{"key":[1,2]}""") })
                .fetch(API, "token", FetchSynchronizedSettingsRequestDto(listOf("key")))
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, malformed.error.code)

        val rateLimited = assertFailsWith<DataException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.TooManyRequests) })
                .set(API, "token", emptyMap(), null)
        }
        assertEquals(AppErrorCode.RATE_LIMITED, rateLimited.error.code)
    }

    @Test
    fun unauthorizedIsInvalidSessionAndForbiddenIsPermissionDenied() = runTest {
        val invalid = assertFailsWith<SessionRejectionException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.Unauthorized) })
                .fetch(API, "token", FetchSynchronizedSettingsRequestDto(emptyList()))
        }
        assertEquals(SessionRejection.INVALID_SESSION, invalid.rejection)

        val denied = assertFailsWith<SessionRejectionException> {
            source(MockEngine { respondJson("{}", HttpStatusCode.Forbidden) })
                .set(API, "token", emptyMap(), null)
        }
        assertEquals(SessionRejection.PERMISSION_DENIED, denied.rejection)
    }

    private fun source(engine: MockEngine): KtorSynchronizedSettingsRemoteDataSource =
        KtorSynchronizedSettingsRemoteDataSource(HttpClient(engine) { install(ContentNegotiation) { json() } })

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

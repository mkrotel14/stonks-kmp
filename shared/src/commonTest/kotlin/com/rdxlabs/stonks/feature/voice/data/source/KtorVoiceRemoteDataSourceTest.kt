package com.rdxlabs.stonks.feature.voice.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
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
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KtorVoiceRemoteDataSourceTest {
    private val apiUrl = "https://chat.example.com/api"
    private val token = "session"

    @Test
    fun joinVoiceCallUsesTheExpectedMethodPathHeadersAndBody() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/channels/channel/join_call", request.url.encodedPath)
            assertEquals(token, request.headers["x-session-token"])
            assertEquals(ContentType.Application.Json, request.body.contentType)
            assertEquals(
                Json.parseToJsonElement("""{"node":"node-one","force_disconnect":true}"""),
                Json.parseToJsonElement(request.bodyText()),
            )
            respondJson("""{"token":"livekit-token","url":"wss://voice.example.com"}""")
        }

        val response = source(engine).joinVoiceCall(apiUrl, token, "channel", "node-one")
        assertEquals("livekit-token", response.token)
        assertEquals("wss://voice.example.com", response.url)
    }

    @Test
    fun joinVoiceCallOmitsTheNodeWhenNoneIsKnown() = runTest {
        val engine = MockEngine { request ->
            assertEquals(
                Json.parseToJsonElement("""{"force_disconnect":true}"""),
                Json.parseToJsonElement(request.bodyText()),
            )
            respondJson("""{"token":"livekit-token","url":"wss://voice.example.com"}""")
        }

        source(engine).joinVoiceCall(apiUrl, token, "channel", null)
    }

    @Test
    fun listVoiceNodesReadsTheRootConfiguration() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/api", request.url.encodedPath)
            respondJson(
                """{"features":{"livekit":{"enabled":true,"nodes":[""" +
                    """{"name":"node-one","lat":0.0,"lon":0.0,"public_url":"wss://voice.example.com"}]}}}"""
            )
        }

        val nodes = source(engine).listVoiceNodes(apiUrl)
        assertEquals("node-one", nodes.single().name)
        assertEquals("wss://voice.example.com", nodes.single().publicUrl)
    }

    @Test
    fun listVoiceNodesToleratesDeploymentsWithoutVoice() = runTest {
        listOf("""{"features":{}}""", """{}""").forEach { body ->
            val nodes = source(MockEngine { respondJson(body) }).listVoiceNodes(apiUrl)
            assertTrue(nodes.isEmpty())
        }
    }

    @Test
    fun httpFailuresMapToSafeErrors() = runTest {
        val forbidden = assertFailsWith<DataException> {
            source(MockEngine { respond("backend secret", HttpStatusCode.Forbidden) })
                .joinVoiceCall(apiUrl, token, "channel", null)
        }
        assertEquals(AppErrorCode.UNAUTHORIZED, forbidden.error.code)
        assertTrue("backend secret" !in forbidden.error.message)

        val malformed = assertFailsWith<DataException> {
            source(MockEngine { respondJson("{}") }).joinVoiceCall(apiUrl, token, "channel", null)
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, malformed.error.code)
    }

    private fun source(engine: HttpClientEngine): KtorVoiceRemoteDataSource =
        KtorVoiceRemoteDataSource(
            HttpClient(engine) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true; explicitNulls = false })
                }
            },
        )
}

private suspend fun HttpRequestData.bodyText(): String = when (val content = body) {
    is io.ktor.http.content.TextContent -> content.text
    is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
    else -> error("Unexpected request body ${content::class}")
}

private fun MockRequestHandleScope.respondJson(
    content: String,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(
    content = content,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

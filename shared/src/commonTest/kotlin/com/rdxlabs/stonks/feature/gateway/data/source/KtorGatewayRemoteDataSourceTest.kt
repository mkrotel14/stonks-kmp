package com.rdxlabs.stonks.feature.gateway.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.gateway.data.repository.GatewayRepositoryFixtures
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class KtorGatewayRemoteDataSourceTest {
    @Test
    fun currentUserPreflightUsesDeploymentApiAndMapsUnauthorizedResponse() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/api/users/@me", request.url.encodedPath)
            assertEquals("secret-token", request.headers["x-session-token"])
            respond("", HttpStatusCode.Unauthorized)
        }
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(json) }
        }
        val source = KtorGatewayRemoteDataSource(client, json)

        val error = assertFailsWith<DataException> {
            source.connect(GatewayRepositoryFixtures.deployment(), "secret-token")
        }

        assertEquals(AppErrorCode.UNAUTHORIZED, error.error.code)
        client.close()
    }

    @Test
    fun mobileGatewayUrlPreservesEndpointAndRepeatedQueryParameters() {
        val endpoint = "wss://chat.example.com:8443/socket?existing=a%2Bb%26c&existing=second&ready=emojis"
        val url = Url(buildGatewayUrl(endpoint, advertiseMobile = true))

        assertEquals("wss", url.protocol.name)
        assertEquals("chat.example.com", url.host)
        assertEquals(8443, url.port)
        assertEquals("/socket", url.encodedPath)
        assertEquals(setOf("existing", "ready", "version", "format", "client"), url.parameters.names())
        assertEquals(listOf("a+b&c", "second"), url.parameters.getAll("existing"))
        assertEquals(listOf("1"), url.parameters.getAll("version"))
        assertEquals(listOf("json"), url.parameters.getAll("format"))
        assertEquals(listOf("mobile"), url.parameters.getAll("client"))
        assertEquals(
            listOf("emojis", "users", "servers", "channels", "members", "channel_unreads", "voice_states"),
            url.parameters.getAll("ready"),
        )
    }

    @Test
    fun mobileGatewayUrlReplacesAnExistingClientAdvert() {
        val endpoint = "wss://chat.example.com/socket?client=desktop&client=mobile"
        val url = Url(buildGatewayUrl(endpoint, advertiseMobile = true))

        assertEquals(listOf("mobile"), url.parameters.getAll("client"))
    }

    @Test
    fun defaultGatewayUrlDoesNotAddOrReplaceAClientAdvert() {
        val endpoint = "wss://chat.example.com/socket"

        assertNull(Url(buildGatewayUrl(endpoint)).parameters["client"])
        assertEquals(listOf("desktop"), Url(buildGatewayUrl("$endpoint?client=desktop")).parameters.getAll("client"))
    }
}

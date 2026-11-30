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
    fun gatewayUrlPreservesEndpointAndRequestsEveryReadyCollection() {
        val url = Url(buildGatewayUrl("wss://chat.example.com/socket?existing=value"))

        assertEquals("wss", url.protocol.name)
        assertEquals("chat.example.com", url.host)
        assertEquals("/socket", url.encodedPath)
        assertEquals("value", url.parameters["existing"])
        assertEquals("1", url.parameters["version"])
        assertEquals("json", url.parameters["format"])
        assertEquals(
            listOf("users", "servers", "channels", "members", "channel_unreads", "voice_states"),
            url.parameters.getAll("ready"),
        )
    }
}

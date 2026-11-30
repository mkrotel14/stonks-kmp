package com.rdxlabs.stonks.feature.deployment.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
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
import kotlin.test.assertIs

class KtorDeploymentRemoteDataSourceTest {
    @Test
    fun discoversADeploymentUsingTheTypedKtorDataSource() = runTest {
        val engine = MockEngine { request ->
            assertEquals("StonksTest/1.0.0", request.headers[HttpHeaders.UserAgent])
            respond(
                content = """{"revolt":"1.0.0","ws":"wss://chat.example.com/ws"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val result = KtorDeploymentRemoteDataSource(client(engine), "StonksTest/1.0.0")
            .discover("https://chat.example.com")

        val success = assertIs<OperationResult.Success<*>>(result)
        assertEquals("https://chat.example.com", success.value.let { it as com.rdxlabs.stonks.feature.deployment.domain.model.Deployment }.url)
    }

    @Test
    fun exposesSafeTypedHttpFailures() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.TooManyRequests) }
        val result = KtorDeploymentRemoteDataSource(client(engine), "StonksTest/1.0.0")
            .discover("https://chat.example.com")

        val failure = assertIs<OperationResult.Failure>(result)
        assertEquals(AppErrorCode.RATE_LIMITED, failure.error.code)
        assertEquals(true, failure.error.retryable)
    }

    private fun client(engine: MockEngine): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }
}

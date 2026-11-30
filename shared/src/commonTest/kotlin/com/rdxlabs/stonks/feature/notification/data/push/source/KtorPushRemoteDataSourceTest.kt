package com.rdxlabs.stonks.feature.notification.data.push.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.notification.data.push.dto.PushSubscriptionDto
import com.rdxlabs.stonks.feature.notification.data.push.model.PushRemoteException
import com.rdxlabs.stonks.feature.notification.data.push.model.PushSessionRejection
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class KtorPushRemoteDataSourceTest {
    @Test
    fun subscribeUsesExactMethodPathHeaderAndBody() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/push/subscribe", request.url.encodedPath)
            assertEquals(SESSION_TOKEN, request.headers["x-session-token"])
            assertEquals(ContentType.Application.Json, request.body.contentType)
            assertEquals(
                Json.parseToJsonElement(
                    """{"endpoint":"https://push.example/sub","p256dh":"public-key","auth":"auth-secret"}""",
                ),
                Json.parseToJsonElement(request.bodyText()),
            )
            respond("", HttpStatusCode.NoContent)
        }

        source(engine).subscribe(
            API_URL,
            SESSION_TOKEN,
            PushSubscriptionDto("https://push.example/sub", "public-key", "auth-secret"),
        )
    }

    @Test
    fun unsubscribeUsesExactMethodPathHeaderAndNoBody() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/push/unsubscribe", request.url.encodedPath)
            assertEquals(SESSION_TOKEN, request.headers["x-session-token"])
            assertEquals("", request.bodyText())
            assertNull(request.headers[HttpHeaders.ContentType])
            respond("", HttpStatusCode.NoContent)
        }

        source(engine).unsubscribe(API_URL, SESSION_TOKEN)
    }

    @Test
    fun acceptsBlank204AndValidJsonButRejectsMalformedNonemptySuccessBodiesConsistently() = runTest {
        source(MockEngine { respond("", HttpStatusCode.NoContent) })
            .subscribe(API_URL, SESSION_TOKEN, PushSubscriptionDto("apn", "", "token"))
        source(MockEngine { respondJson("{}") }).unsubscribe(API_URL, SESSION_TOKEN)

        val subscribeFailure = assertFailsWith<PushRemoteException> {
            source(MockEngine { respond("not-json", HttpStatusCode.OK) })
                .subscribe(API_URL, SESSION_TOKEN, PushSubscriptionDto("fcm", "", "token"))
        }
        val unsubscribeFailure = assertFailsWith<PushRemoteException> {
            source(MockEngine { respond("not-json", HttpStatusCode.OK) }).unsubscribe(API_URL, SESSION_TOKEN)
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, subscribeFailure.error.code)
        assertEquals(AppErrorCode.SERVER_FAILURE, unsubscribeFailure.error.code)
    }

    @Test
    fun distinguishesUnauthorizedFromForbiddenAndMapsOtherFailures() = runTest {
        suspend fun failure(status: HttpStatusCode): PushRemoteException = assertFailsWith {
            source(MockEngine { respond("", status) }).unsubscribe(API_URL, SESSION_TOKEN)
        }

        assertEquals(PushSessionRejection.INVALID_SESSION, failure(HttpStatusCode.Unauthorized).rejection)
        assertEquals(PushSessionRejection.PERMISSION_DENIED, failure(HttpStatusCode.Forbidden).rejection)
        assertEquals(AppErrorCode.INVALID_INPUT, failure(HttpStatusCode.BadRequest).error.code)
        assertEquals(AppErrorCode.RATE_LIMITED, failure(HttpStatusCode.TooManyRequests).error.code)
        assertEquals(AppErrorCode.SERVER_FAILURE, failure(HttpStatusCode.InternalServerError).error.code)
    }

    @Test
    fun preservesCancellationAndConvertsTransportFailures() = runTest {
        assertFailsWith<CancellationException> {
            source(MockEngine { throw CancellationException("cancelled") }).unsubscribe(API_URL, SESSION_TOKEN)
        }
        val unavailable = assertFailsWith<PushRemoteException> {
            source(MockEngine { error("transport details") }).unsubscribe(API_URL, SESSION_TOKEN)
        }
        assertEquals(AppErrorCode.NETWORK_UNAVAILABLE, unavailable.error.code)
        assertEquals("The push service is unavailable. Try again.", unavailable.error.message)
    }

    private fun source(engine: MockEngine): KtorPushRemoteDataSource = KtorPushRemoteDataSource(
        HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        },
    )

    private companion object {
        const val API_URL: String = "https://chat.example/api"
        const val SESSION_TOKEN: String = "session-secret"
    }
}

private fun MockRequestHandleScope.respondJson(
    content: String,
    status: HttpStatusCode = HttpStatusCode.OK,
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

package com.rdxlabs.stonks.feature.messaging.data

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.messaging.data.dto.EditMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageSortDto
import com.rdxlabs.stonks.feature.messaging.data.dto.QueryMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.RemoveReactionRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SearchMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SendMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.source.KtorMessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.toByteArray
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KtorMessagingRemoteDataSourceTest {
    private val api = MessagingDataTestFixtures.API_URL
    private val token = MessagingDataTestFixtures.TOKEN

    @Test
    fun everyMessagingOperationUsesExpectedMethodPathQueryHeaderAndBody() = runTest {
        data class Expected(
            val method: HttpMethod,
            val path: String,
            val query: String = "",
            val body: String? = null,
            val response: String = ""
        )

        val expected = listOf(
            Expected(
                HttpMethod.Get,
                "/api/channels/channel/messages",
                "limit=25&before=b&after=a&sort=Oldest&include_users=true",
                response = "[${MessagingDataTestFixtures.MESSAGE_JSON}]"
            ),
            Expected(
                HttpMethod.Get,
                "/api/channels/channel/messages/message",
                response = MessagingDataTestFixtures.MESSAGE_JSON
            ),
            Expected(
                HttpMethod.Post,
                "/api/channels/channel/search",
                body = """{"query":"term","pinned":true,"limit":5,"sort":"Latest","include_users":true}""",
                response = "[${MessagingDataTestFixtures.MESSAGE_JSON}]"
            ),
            Expected(
                HttpMethod.Post,
                "/api/channels/channel/messages",
                body = """{"content":"hello"}""",
                response = MessagingDataTestFixtures.MESSAGE_JSON
            ),
            Expected(
                HttpMethod.Patch,
                "/api/channels/channel/messages/message",
                body = """{"content":"edited"}""",
                response = MessagingDataTestFixtures.MESSAGE_JSON
            ),
            Expected(HttpMethod.Delete, "/api/channels/channel/messages/message"),
            Expected(HttpMethod.Delete, "/api/channels/channel/messages/bulk", body = """{"ids":["one","two"]}"""),
            Expected(HttpMethod.Post, "/api/channels/channel/messages/message/pin"),
            Expected(HttpMethod.Delete, "/api/channels/channel/messages/message/pin"),
            Expected(HttpMethod.Put, "/api/channels/channel/ack/message"),
            Expected(HttpMethod.Put, "/api/channels/channel/messages/message/reactions/%F0%9F%94%A5"),
            Expected(
                HttpMethod.Delete,
                "/api/channels/channel/messages/message/reactions/%F0%9F%94%A5",
                "user_id=user&remove_all=true"
            ),
            Expected(HttpMethod.Delete, "/api/channels/channel/messages/message/reactions"),
        )
        var index = 0
        val engine = MockEngine { request ->
            val item = expected[index++]
            assertEquals(item.method, request.method)
            assertEquals(item.path, request.url.encodedPath)
            assertEquals(item.query, request.url.encodedQuery)
            assertEquals(token, request.headers["x-session-token"])
            if (item.body == null) {
                assertEquals("", request.bodyText())
                assertNull(request.headers[HttpHeaders.ContentType])
            } else {
                assertEquals(ContentType.Application.Json, request.body.contentType)
                assertEquals(Json.parseToJsonElement(item.body), Json.parseToJsonElement(request.bodyText()))
            }
            if (index == 4) assertEquals("idempotency", request.headers["Idempotency-Key"])
            respondJson(item.response)
        }
        val source = source(engine)

        source.fetchMessages(
            api,
            token,
            "channel",
            QueryMessagesRequestDto(25, "b", "a", MessageSortDto.Oldest, includeUsers = true)
        )
        source.fetchMessage(api, token, "channel", "message")
        source.searchMessages(
            api,
            token,
            "channel",
            SearchMessagesRequestDto("term", true, 5, sort = MessageSortDto.Latest, includeUsers = true)
        )
        source.sendMessage(api, token, "channel", "idempotency", SendMessageRequestDto(content = "hello"))
        source.editMessage(api, token, "channel", "message", EditMessageRequestDto("edited"))
        source.deleteMessage(api, token, "channel", "message")
        source.deleteMessages(api, token, "channel", listOf("one", "two"))
        source.setPinned(api, token, "channel", "message", true)
        source.setPinned(api, token, "channel", "message", false)
        source.acknowledge(api, token, "channel", "message")
        source.addReaction(api, token, "channel", "message", "🔥")
        source.removeReaction(api, token, "channel", "message", "🔥", RemoveReactionRequestDto("user", true))
        source.clearReactions(api, token, "channel", "message")
        assertEquals(expected.size, index)
    }

    @Test
    fun statusMalformedNetworkAndCancellationBehaviorIsTypedAndSafe() = runTest {
        data class Case(val status: HttpStatusCode, val code: AppErrorCode, val retryable: Boolean)
        listOf(
            Case(HttpStatusCode.Unauthorized, AppErrorCode.UNAUTHORIZED, false),
            Case(HttpStatusCode.NotFound, AppErrorCode.NOT_FOUND, false),
            Case(HttpStatusCode.TooManyRequests, AppErrorCode.RATE_LIMITED, true),
            Case(HttpStatusCode.BadRequest, AppErrorCode.INVALID_INPUT, false),
            Case(HttpStatusCode.InternalServerError, AppErrorCode.SERVER_FAILURE, true),
        ).forEach { case ->
            val failure = assertFailsWith<DataException> {
                source(MockEngine { respond("backend secret", case.status) }).fetchMessage(
                    api,
                    token,
                    "channel",
                    "message"
                )
            }
            assertEquals(case.code, failure.error.code)
            assertEquals(case.retryable, failure.error.retryable)
            assertTrue("backend secret" !in failure.error.message)
        }

        listOf("", "not-json", "{}").forEach { body ->
            val failure = assertFailsWith<DataException> {
                source(MockEngine { respondJson(body) }).fetchMessage(api, token, "channel", "message")
            }
            assertEquals(AppErrorCode.SERVER_FAILURE, failure.error.code)
            assertEquals(false, failure.error.retryable)
        }
        val network = assertFailsWith<DataException> {
            source(MockEngine { error("socket closed") }).fetchMessage(api, token, "channel", "message")
        }
        assertEquals(AppErrorCode.NETWORK_UNAVAILABLE, network.error.code)
        assertFailsWith<CancellationException> {
            source(MockEngine { throw CancellationException("cancelled") }).fetchMessage(
                api,
                token,
                "channel",
                "message"
            )
        }
    }

    @Test
    fun forbiddenIsUnauthorizedSoRepositoriesCanCleanUpRejectedCredentials() = runTest {
        val failure = assertFailsWith<DataException> {
            source(MockEngine { respond("forbidden", HttpStatusCode.Forbidden) })
                .fetchMessage(api, token, "channel", "message")
        }
        assertEquals(AppErrorCode.UNAUTHORIZED, failure.error.code)
        assertEquals(false, failure.error.retryable)
    }

    @Test
    fun uploadBuildsExactMultipartAndReportsDeterministicProgress() = runTest {
        val bytes = "abcdef".encodeToByteArray()
        val progress = mutableListOf<AttachmentUploadProgress>()
        val sourceFile =
            TestAttachmentSource(sizeBytes = 6, chunks = listOf(bytes.copyOfRange(0, 2), bytes.copyOfRange(2, 6)))
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/attachments", request.url.encodedPath)
            assertEquals(token, request.headers["x-session-token"])
            val multipart = assertIs<MultiPartFormDataContent>(request.body)
            val wire = multipart.bytes().decodeToString()
            assertTrue("name=file" in wire)
            assertTrue("filename=report.txt" in wire)
            assertTrue("Content-Type: text/plain" in wire)
            assertTrue("abcdef" in wire)
            respondJson("""{"id":"uploaded"}""")
        }

        val response =
            source(engine).uploadAttachment(MessagingDataTestFixtures.AUTUMN_URL, token, sourceFile, 10, progress::add)
        assertEquals("uploaded", response.id)
        assertEquals(listOf(2L, 6L), progress.map { it.bytesUploaded })
        assertEquals(listOf(6L, 6L), progress.map { it.totalBytes })
        assertEquals(listOf(6, 4, 1), sourceFile.requestedSizes)
    }

    @Test
    fun uploadRejectsDeclaredEarlyExtraEmptyAndOversizedSourcesBeforeNetwork() = runTest {
        suspend fun rejected(file: TestAttachmentSource, maximum: Long = 10): DataException {
            var requests = 0
            val failure = assertFailsWith<DataException> {
                source(MockEngine { requests++; respondJson("""{"id":"unexpected"}""") })
                    .uploadAttachment(MessagingDataTestFixtures.AUTUMN_URL, token, file, maximum) {}
            }
            assertEquals(0, requests)
            assertEquals(AppErrorCode.INVALID_INPUT, failure.error.code)
            return failure
        }

        rejected(TestAttachmentSource(sizeBytes = 3, chunks = listOf("ab".encodeToByteArray())))
        rejected(
            TestAttachmentSource(
                sizeBytes = 2,
                chunks = listOf("ab".encodeToByteArray(), "c".encodeToByteArray())
            )
        )
        rejected(TestAttachmentSource(sizeBytes = 2, chunks = listOf(byteArrayOf())))
        rejected(TestAttachmentSource(sizeBytes = 11, chunks = emptyList()), maximum = 10)
        rejected(TestAttachmentSource(sizeBytes = -1, chunks = emptyList()))
        rejected(TestAttachmentSource(sizeBytes = 0, chunks = emptyList()))
    }

    private fun source(engine: HttpClientEngine): KtorMessagingRemoteDataSource = KtorMessagingRemoteDataSource(
        HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        },
    )

    private suspend fun MultiPartFormDataContent.bytes(): ByteArray = coroutineScope {
        val channel = ByteChannel()
        launch {
            writeTo(channel)
            channel.close()
        }
        channel.toByteArray()
    }
}

private suspend fun HttpRequestData.bodyText(): String = when (val content = body) {
    is TextContent -> content.text
    is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
    is OutgoingContent.NoContent -> ""
    else -> error("Unexpected request body ${content::class}")
}

private fun MockRequestHandleScope.respondJson(content: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(
    content = content,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

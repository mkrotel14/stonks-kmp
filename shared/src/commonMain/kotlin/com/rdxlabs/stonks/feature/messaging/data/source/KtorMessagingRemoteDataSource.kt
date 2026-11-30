package com.rdxlabs.stonks.feature.messaging.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.messaging.data.dto.BulkDeleteMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.EditMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessagePageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageUploadResponseDto
import com.rdxlabs.stonks.feature.messaging.data.dto.QueryMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.RemoveReactionRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SearchMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SendMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal class KtorMessagingRemoteDataSource(
    private val client: HttpClient,
) : MessagingRemoteDataSource {
    override suspend fun fetchMessages(
        apiUrl: String,
        token: String,
        channelId: String,
        query: QueryMessagesRequestDto,
    ): MessagePageDto = responseOperation(MessagePageDto.serializer()) {
        client.get(endpoint(apiUrl, "channels", channelId, "messages")) {
            sessionToken(token)
            query.limit?.let { url.parameters.append("limit", it.toString()) }
            query.before?.let { url.parameters.append("before", it) }
            query.after?.let { url.parameters.append("after", it) }
            query.sort?.let { url.parameters.append("sort", it.name) }
            query.nearby?.let { url.parameters.append("nearby", it) }
            query.includeUsers?.let { url.parameters.append("include_users", it.toString()) }
        }
    }

    override suspend fun fetchMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
    ): MessageDto = responseOperation(MessageDto.serializer()) {
        client.get(endpoint(apiUrl, "channels", channelId, "messages", messageId)) { sessionToken(token) }
    }

    override suspend fun searchMessages(
        apiUrl: String,
        token: String,
        channelId: String,
        request: SearchMessagesRequestDto,
    ): MessagePageDto = responseOperation(MessagePageDto.serializer()) {
        client.post(endpoint(apiUrl, "channels", channelId, "search")) { authenticatedJson(token, request) }
    }

    override suspend fun sendMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        idempotencyKey: String,
        request: SendMessageRequestDto,
    ): MessageDto = responseOperation(MessageDto.serializer()) {
        client.post(endpoint(apiUrl, "channels", channelId, "messages")) {
            authenticatedJson(token, request)
            header("Idempotency-Key", idempotencyKey)
        }
    }

    override suspend fun editMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        request: EditMessageRequestDto,
    ): MessageDto = responseOperation(MessageDto.serializer()) {
        client.patch(endpoint(apiUrl, "channels", channelId, "messages", messageId)) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun deleteMessage(apiUrl: String, token: String, channelId: String, messageId: String) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "channels", channelId, "messages", messageId)) { sessionToken(token) }
        }
    }

    override suspend fun deleteMessages(apiUrl: String, token: String, channelId: String, messageIds: List<String>) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "channels", channelId, "messages", "bulk")) {
                authenticatedJson(token, BulkDeleteMessagesRequestDto(messageIds))
            }
        }
    }

    override suspend fun setPinned(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        pinned: Boolean,
    ) {
        emptyOperation {
            val url = endpoint(apiUrl, "channels", channelId, "messages", messageId, "pin")
            if (pinned) client.post(url) { sessionToken(token) } else client.delete(url) { sessionToken(token) }
        }
    }

    override suspend fun acknowledge(apiUrl: String, token: String, channelId: String, messageId: String) {
        emptyOperation {
            client.put(endpoint(apiUrl, "channels", channelId, "ack", messageId)) { sessionToken(token) }
        }
    }

    override suspend fun addReaction(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        emoji: String,
    ) {
        emptyOperation {
            client.put(endpoint(apiUrl, "channels", channelId, "messages", messageId, "reactions", emoji)) {
                sessionToken(token)
            }
        }
    }

    override suspend fun removeReaction(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        emoji: String,
        request: RemoveReactionRequestDto,
    ) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "channels", channelId, "messages", messageId, "reactions", emoji)) {
                sessionToken(token)
                request.userId?.let { url.parameters.append("user_id", it) }
                request.removeAll?.let { url.parameters.append("remove_all", it.toString()) }
            }
        }
    }

    override suspend fun clearReactions(apiUrl: String, token: String, channelId: String, messageId: String) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "channels", channelId, "messages", messageId, "reactions")) {
                sessionToken(token)
            }
        }
    }

    override suspend fun uploadAttachment(
        autumnUrl: String,
        token: String,
        source: AttachmentUploadSource,
        maximumBytes: Long,
        onProgress: (AttachmentUploadProgress) -> Unit,
    ): MessageUploadResponseDto = execute {
        val bytes = readValidatedAttachment(source, maximumBytes, onProgress)
        responseOperation(MessageUploadResponseDto.serializer()) {
            client.post(endpoint(autumnUrl, "attachments")) {
                sessionToken(token)
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append(
                                key = "file",
                                value = bytes,
                                headers = io.ktor.http.Headers.build {
                                    append(HttpHeaders.ContentType, source.contentType)
                                    append(
                                        HttpHeaders.ContentDisposition,
                                        ContentDisposition.File
                                            .withParameter(ContentDisposition.Parameters.FileName, source.filename)
                                            .toString(),
                                    )
                                },
                            )
                        },
                    ),
                )
            }
        }
    }

    private suspend fun readValidatedAttachment(
        source: AttachmentUploadSource,
        maximumBytes: Long,
        onProgress: (AttachmentUploadProgress) -> Unit,
    ): ByteArray {
        val expected = source.sizeBytes
        if (expected <= 0 || expected > maximumBytes || expected > Int.MAX_VALUE.toLong()) {
            invalidInput("Attachment size is outside the supported deployment limit.")
        }

        // Ktor common multipart accepts a ByteArray portably across all configured engines. Buffering is therefore
        // intentional and strictly bounded by the already validated deployment limit; no platform stream type leaks out.
        val result = ByteArray(expected.toInt())
        var offset = 0
        while (offset < result.size) {
            val requested = minOf(READ_CHUNK_BYTES, result.size - offset)
            val chunk = source.readChunk(requested)
                ?: invalidInput("Attachment source ended before its declared size.")
            if (chunk.isEmpty() || chunk.size > requested) {
                invalidInput("Attachment source returned an invalid chunk.")
            }
            chunk.copyInto(result, destinationOffset = offset)
            offset += chunk.size
            onProgress(AttachmentUploadProgress(offset.toLong(), expected))
        }
        if (source.readChunk(1) != null) {
            invalidInput("Attachment source contains more bytes than its declared size.")
        }
        return result
    }

    private suspend fun emptyOperation(request: suspend () -> HttpResponse) {
        execute { requireSuccess(request()) }
    }

    private suspend fun <T> responseOperation(
        serializer: KSerializer<T>,
        request: suspend () -> HttpResponse,
    ): T = execute {
        val response = request()
        requireSuccess(response)
        decode(response.bodyAsText(), serializer)
    }

    private fun requireSuccess(response: HttpResponse) {
        val status = response.status.value
        if (status in 200..299) return
        throw DataException(
            when (status) {
                401, 403 -> AppError(
                    AppErrorCode.UNAUTHORIZED,
                    "Your session is not authorized for this request.",
                    false
                )

                404 -> AppError(AppErrorCode.NOT_FOUND, "The requested messaging resource was not found.", false)
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many messaging requests. Try again shortly.", true)
                in 400..499 -> AppError(AppErrorCode.INVALID_INPUT, "The server rejected the messaging request.", false)
                else -> AppError(
                    AppErrorCode.SERVER_FAILURE,
                    "The messaging service could not complete the request.",
                    true
                )
            },
        )
    }

    private fun <T> decode(body: String, serializer: KSerializer<T>): T = try {
        json.decodeFromString(serializer, body)
    } catch (_: SerializationException) {
        invalidResponse()
    } catch (_: IllegalArgumentException) {
        invalidResponse()
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(
            AppError(AppErrorCode.NETWORK_UNAVAILABLE, "The messaging service is unavailable. Try again.", true),
        )
    }

    private fun endpoint(baseUrl: String, vararg segments: String): String = URLBuilder(baseUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private inline fun <reified T> HttpRequestBuilder.authenticatedJson(token: String, body: T) {
        sessionToken(token)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private fun invalidInput(message: String): Nothing = throw DataException(
        AppError(AppErrorCode.INVALID_INPUT, message, retryable = false),
    )

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid messaging response.", retryable = false),
    )

    private companion object {
        const val READ_CHUNK_BYTES: Int = 64 * 1024
        val json: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
    }
}

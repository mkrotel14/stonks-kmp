package com.rdxlabs.stonks.feature.messaging.data

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.messaging.data.dto.EditMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessagePageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageUploadResponseDto
import com.rdxlabs.stonks.feature.messaging.data.dto.QueryMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.RemoveReactionRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SearchMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SendMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.source.MessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource

internal object MessagingDataTestFixtures {
    const val API_URL = "https://chat.example/api"
    const val AUTUMN_URL = "https://files.example"
    const val TOKEN = "secret-token"
    const val MESSAGE_JSON = """{"_id":"message","channel":"channel","author":"user","content":"hello"}"""

    fun deployment(
        apiUrl: String = API_URL,
        autumnUrl: String? = AUTUMN_URL,
        attachmentLimit: Long = 1_000_000,
    ): Deployment = Deployment(
        url = "https://chat.example",
        displayName = "Test",
        official = false,
        apiVersion = "0.6",
        capabilities = DeploymentCapabilities(
            emailVerification = false,
            inviteOnly = false,
            captcha = CaptchaConfiguration(false, null),
            attachmentSizeLimit = attachmentLimit,
        ),
        endpoints = DeploymentEndpoints(apiUrl, "wss://chat.example", autumnUrl, null, null, false),
    )

    fun message(id: String = "message", author: String? = "user"): MessageDto =
        MessageDto(id = id, channel = "channel", author = author, content = "hello")
}

internal class FakeMessagingSessionStore : SecureSessionStore {
    val credentials = mutableMapOf<String, SessionCredential>()
    val removedKeys = mutableListOf<String>()
    var readFailure: Throwable? = null
    var removeFailure: Throwable? = null
    var reads = 0

    override suspend fun read(deploymentKey: String): SessionCredential? {
        reads++
        readFailure?.let { throw it }
        return credentials[deploymentKey]
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        credentials[deploymentKey] = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removeFailure?.let { throw it }
        removedKeys += deploymentKey
        credentials.remove(deploymentKey)
    }
}

internal class FakeMessagingRemoteDataSource : MessagingRemoteDataSource {
    val calls = mutableListOf<String>()
    var failure: Throwable? = null
    var message = MessagingDataTestFixtures.message()
    var page = MessagePageDto(listOf(message))
    var uploadResponse = MessageUploadResponseDto("attachment")

    private fun record(name: String) {
        calls += name
        failure?.let { throw it }
    }

    override suspend fun fetchMessages(
        apiUrl: String,
        token: String,
        channelId: String,
        query: QueryMessagesRequestDto
    ): MessagePageDto {
        record("fetchMessages")
        return page
    }

    override suspend fun fetchMessage(apiUrl: String, token: String, channelId: String, messageId: String): MessageDto {
        record("fetchMessage")
        return message
    }

    override suspend fun searchMessages(
        apiUrl: String,
        token: String,
        channelId: String,
        request: SearchMessagesRequestDto
    ): MessagePageDto {
        record("searchMessages")
        return page
    }

    override suspend fun sendMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        idempotencyKey: String,
        request: SendMessageRequestDto
    ): MessageDto {
        record("sendMessage")
        return message
    }

    override suspend fun editMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        request: EditMessageRequestDto
    ): MessageDto {
        record("editMessage")
        return message
    }

    override suspend fun deleteMessage(apiUrl: String, token: String, channelId: String, messageId: String) =
        record("deleteMessage")

    override suspend fun deleteMessages(apiUrl: String, token: String, channelId: String, messageIds: List<String>) =
        record("deleteMessages")

    override suspend fun setPinned(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        pinned: Boolean
    ) = record("setPinned")

    override suspend fun acknowledge(apiUrl: String, token: String, channelId: String, messageId: String) =
        record("acknowledge")

    override suspend fun addReaction(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        emoji: String
    ) = record("addReaction")

    override suspend fun removeReaction(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        emoji: String,
        request: RemoveReactionRequestDto
    ) = record("removeReaction")

    override suspend fun clearReactions(apiUrl: String, token: String, channelId: String, messageId: String) =
        record("clearReactions")

    override suspend fun uploadAttachment(
        autumnUrl: String,
        token: String,
        source: AttachmentUploadSource,
        maximumBytes: Long,
        onProgress: (AttachmentUploadProgress) -> Unit,
    ): MessageUploadResponseDto {
        record("uploadAttachment")
        return uploadResponse
    }
}

internal class TestAttachmentSource(
    override val filename: String = "report.txt",
    override val contentType: String = "text/plain",
    override val sizeBytes: Long,
    chunks: List<ByteArray>,
    private val closeFailure: Throwable? = null,
) : AttachmentUploadSource {
    private val remaining = chunks.toMutableList()
    val requestedSizes = mutableListOf<Int>()
    var closeCalls = 0

    override suspend fun readChunk(maxBytes: Int): ByteArray? {
        requestedSizes += maxBytes
        return if (remaining.isEmpty()) null else remaining.removeAt(0)
    }

    override suspend fun close() {
        closeCalls++
        closeFailure?.let { throw it }
    }
}

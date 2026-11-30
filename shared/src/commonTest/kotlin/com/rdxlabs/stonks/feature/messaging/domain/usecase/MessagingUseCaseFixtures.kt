package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAuthor
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionSet

internal object MessagingUseCaseFixtures {
    const val CHANNEL_ID = "channel"
    const val SERVER_ID = "server"
    const val USER_ID = "actor"
    const val OTHER_USER_ID = "other"
    const val MESSAGE_ID = "message"

    val deployment = Deployment(
        "https://example.test", "Test", false, "0.8",
        DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1_000),
        DeploymentEndpoints("https://example.test/api", "wss://example.test", null, null, null, false),
    )
    val author = MessageAuthor(USER_ID, MessageAuthor.Kind.USER, "actor")
    val otherAuthor = MessageAuthor(OTHER_USER_ID, MessageAuthor.Kind.USER, "other")
    val message = Message(MESSAGE_ID, channelId = CHANNEL_ID, author = author, content = "hello")
    val query = MessageQuery.History()
    val search = MessageSearchRequest(query = "hello")
    val send = SendMessageRequest(CHANNEL_ID, content = "hello", idempotencyKey = "key")
    val edit = EditMessageRequest(content = "edited")

    fun snapshot(
        vararg permissions: Permission,
        channel: Channel = channel(),
    ): GatewaySnapshot {
        val bits = PermissionSet.of(*permissions).rawValue
        val user = user(USER_ID)
        val server =
            Server(SERVER_ID, "Server", null, null, null, "owner", listOf(CHANNEL_ID), emptyList(), bits, emptyMap())
        val member = Member(MemberId(SERVER_ID, USER_ID), null, null, null, emptyList(), null, null)
        return GatewaySnapshot(
            user,
            mapOf(OTHER_USER_ID to user(OTHER_USER_ID)),
            mapOf(SERVER_ID to server),
            mapOf(channel.id to channel),
            mapOf(member.id to member),
            emptyMap(),
            emptyMap(),
        )
    }

    fun channel(serverId: String? = SERVER_ID) = Channel(
        CHANNEL_ID, "TextChannel", "general", null, serverId, emptyList(), null, USER_ID,
        null, null, emptyMap(), null, false,
    )

    private fun user(id: String) = User(id, id, null, null, null, null, null, true, false, null, null)
}

internal class FakeMessagingRepository : MessagingRepository {
    data class Call(val operation: String, val arguments: List<Any?>)

    val calls = mutableListOf<Call>()
    var failure: OperationResult.Failure? = null
    var throwable: Throwable? = null
    var message = MessagingUseCaseFixtures.message

    private fun <T> result(operation: String, value: T, vararg arguments: Any?): OperationResult<T> {
        calls += Call(operation, arguments.toList())
        throwable?.let { throw it }
        return failure ?: OperationResult.Success(value)
    }

    override suspend fun fetchMessages(deployment: Deployment, channelId: String, query: MessageQuery) =
        result("fetchMessages", MessagePage(listOf(message), false), deployment, channelId, query)

    override suspend fun fetchMessage(deployment: Deployment, channelId: String, messageId: String) =
        result("fetchMessage", message, deployment, channelId, messageId)

    override suspend fun searchMessages(deployment: Deployment, channelId: String, request: MessageSearchRequest) =
        result("searchMessages", MessagePage(listOf(message), false), deployment, channelId, request)

    override suspend fun sendMessage(deployment: Deployment, request: SendMessageRequest) =
        result("sendMessage", message, deployment, request)

    override suspend fun editMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        request: EditMessageRequest,
    ) = result("editMessage", message, deployment, channelId, messageId, request)

    override suspend fun deleteMessage(deployment: Deployment, channelId: String, messageId: String) =
        result("deleteMessage", Unit, deployment, channelId, messageId)

    override suspend fun deleteMessages(deployment: Deployment, channelId: String, messageIds: List<String>) =
        result("deleteMessages", Unit, deployment, channelId, messageIds)

    override suspend fun setPinned(deployment: Deployment, channelId: String, messageId: String, pinned: Boolean) =
        result("setPinned", Unit, deployment, channelId, messageId, pinned)

    override suspend fun acknowledge(deployment: Deployment, channelId: String, messageId: String) =
        result("acknowledge", Unit, deployment, channelId, messageId)

    override suspend fun addReaction(deployment: Deployment, channelId: String, messageId: String, emoji: String) =
        result("addReaction", Unit, deployment, channelId, messageId, emoji)

    override suspend fun removeReaction(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        emoji: String,
        removal: ReactionRemoval,
    ) = result("removeReaction", Unit, deployment, channelId, messageId, emoji, removal)

    override suspend fun clearReactions(deployment: Deployment, channelId: String, messageId: String) =
        result("clearReactions", Unit, deployment, channelId, messageId)

    companion object {
        val expectedFailure = OperationResult.Failure(AppError(AppErrorCode.SERVER_FAILURE, "failed", true))
    }
}

package com.rdxlabs.stonks.feature.messaging.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest

public interface MessagingRepository {
    public suspend fun fetchMessages(
        deployment: Deployment,
        channelId: String,
        query: MessageQuery
    ): OperationResult<MessagePage>

    public suspend fun fetchMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String
    ): OperationResult<Message>

    public suspend fun searchMessages(
        deployment: Deployment,
        channelId: String,
        request: MessageSearchRequest
    ): OperationResult<MessagePage>

    public suspend fun sendMessage(deployment: Deployment, request: SendMessageRequest): OperationResult<Message>
    public suspend fun editMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        request: EditMessageRequest
    ): OperationResult<Message>

    public suspend fun deleteMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String
    ): OperationResult<Unit>

    public suspend fun deleteMessages(
        deployment: Deployment,
        channelId: String,
        messageIds: List<String>
    ): OperationResult<Unit>

    public suspend fun setPinned(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        pinned: Boolean
    ): OperationResult<Unit>

    public suspend fun acknowledge(deployment: Deployment, channelId: String, messageId: String): OperationResult<Unit>
    public suspend fun addReaction(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        emoji: String
    ): OperationResult<Unit>

    public suspend fun removeReaction(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        emoji: String,
        removal: ReactionRemoval = ReactionRemoval.CurrentUser,
    ): OperationResult<Unit>

    public suspend fun clearReactions(
        deployment: Deployment,
        channelId: String,
        messageId: String
    ): OperationResult<Unit>
}

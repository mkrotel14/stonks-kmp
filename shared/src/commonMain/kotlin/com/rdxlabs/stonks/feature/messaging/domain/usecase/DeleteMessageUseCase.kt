package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository

public class DeleteMessageUseCase(
    private val repository: MessagingRepository,
    private val authorization: MessagingAuthorizationPolicy = MessagingAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        channelId: String,
        messageId: String,
        message: Message? = null,
    ): OperationResult<Unit> {
        authorization.requireDelete(snapshot, channelId, messageId, message)?.let {
            return OperationResult.Failure(it)
        }
        return repository.deleteMessage(deployment, channelId, messageId)
    }
}

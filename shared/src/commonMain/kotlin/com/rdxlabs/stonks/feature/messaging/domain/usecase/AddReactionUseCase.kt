package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository

public class AddReactionUseCase(
    private val repository: MessagingRepository,
    private val authorization: MessagingAuthorizationPolicy = MessagingAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        channelId: String,
        messageId: String,
        emoji: String,
    ): OperationResult<Unit> {
        authorization.requireReaction(snapshot, channelId)?.let { return OperationResult.Failure(it) }
        return repository.addReaction(deployment, channelId, messageId, emoji)
    }
}

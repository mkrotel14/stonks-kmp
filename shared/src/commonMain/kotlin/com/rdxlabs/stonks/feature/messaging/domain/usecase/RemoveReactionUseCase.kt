package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository

public class RemoveReactionUseCase(
    private val repository: MessagingRepository,
    private val authorization: MessagingAuthorizationPolicy = MessagingAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        channelId: String,
        messageId: String,
        emoji: String,
        removal: ReactionRemoval = ReactionRemoval.CurrentUser,
    ): OperationResult<Unit> {
        authorization.requireReactionRemoval(snapshot, channelId, removal)?.let {
            return OperationResult.Failure(it)
        }
        return repository.removeReaction(deployment, channelId, messageId, emoji, removal)
    }
}

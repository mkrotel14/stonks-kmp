package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository

public class SearchMessagesUseCase(
    private val repository: MessagingRepository,
    private val authorization: MessagingAuthorizationPolicy = MessagingAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        channelId: String,
        request: MessageSearchRequest,
    ): OperationResult<MessagePage> {
        authorization.requireRead(snapshot, channelId)?.let { return OperationResult.Failure(it) }
        return repository.searchMessages(deployment, channelId, request)
    }
}

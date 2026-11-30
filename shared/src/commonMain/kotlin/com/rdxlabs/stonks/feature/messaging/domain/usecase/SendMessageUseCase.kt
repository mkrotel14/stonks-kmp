package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository

public class SendMessageUseCase(
    private val repository: MessagingRepository,
    private val authorization: MessagingAuthorizationPolicy = MessagingAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        request: SendMessageRequest,
    ): OperationResult<Message> {
        authorization.requireSend(snapshot, request)?.let { return OperationResult.Failure(it) }
        return repository.sendMessage(deployment, request)
    }
}

package com.rdxlabs.stonks.feature.gateway.domain.repository

import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionStatus
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayEvent
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

public interface GatewayRepository {
    public val status: StateFlow<ConnectionStatus>
    public val snapshot: StateFlow<GatewaySnapshot?>
    public val events: SharedFlow<GatewayEvent>
    public val messagingEvents: SharedFlow<MessagingGatewayMutation>

    public suspend fun start(deployment: Deployment)
    public suspend fun stop()
    public suspend fun setTyping(channelId: String, typing: Boolean)
    public suspend fun dispose()
}

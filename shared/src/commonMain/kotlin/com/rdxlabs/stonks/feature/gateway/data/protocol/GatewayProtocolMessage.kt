package com.rdxlabs.stonks.feature.gateway.data.protocol

import com.rdxlabs.stonks.feature.gateway.data.dto.ReadyPayloadDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UserDto
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayEvent
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation

internal sealed class GatewayProtocolMessage {
    data object Authenticated : GatewayProtocolMessage()
    data class Ready(val payload: ReadyPayloadDto, val currentUser: UserDto? = null) : GatewayProtocolMessage()
    data class Event(val event: GatewayEvent) : GatewayProtocolMessage()
    data class MessagingMutation(val mutation: MessagingGatewayMutation) : GatewayProtocolMessage()
    data class AuthenticationError(val message: String?) : GatewayProtocolMessage()
    data class InvalidPayload(val messageType: String?) : GatewayProtocolMessage()
    data object LoggedOut : GatewayProtocolMessage()
    data object Pong : GatewayProtocolMessage()
}

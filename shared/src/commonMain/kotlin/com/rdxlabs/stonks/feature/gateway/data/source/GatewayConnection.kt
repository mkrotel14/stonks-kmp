package com.rdxlabs.stonks.feature.gateway.data.source

import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolMessage
import kotlinx.coroutines.flow.Flow

internal interface GatewayConnection {
    val messages: Flow<GatewayProtocolMessage>

    suspend fun setTyping(channelId: String, typing: Boolean)

    suspend fun close()
}

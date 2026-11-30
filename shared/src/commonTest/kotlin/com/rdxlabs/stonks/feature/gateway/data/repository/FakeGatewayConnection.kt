package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolMessage
import com.rdxlabs.stonks.feature.gateway.data.source.GatewayConnection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

internal class FakeGatewayConnection : GatewayConnection {
    private val mutableMessages = MutableSharedFlow<GatewayProtocolMessage>(extraBufferCapacity = 16)
    override val messages: Flow<GatewayProtocolMessage> = mutableMessages
    val typingCommands = mutableListOf<Pair<String, Boolean>>()
    var closed: Boolean = false
        private set

    suspend fun emit(message: GatewayProtocolMessage) {
        mutableMessages.emit(message)
    }

    override suspend fun setTyping(channelId: String, typing: Boolean) {
        typingCommands += channelId to typing
    }

    override suspend fun close() {
        closed = true
    }
}

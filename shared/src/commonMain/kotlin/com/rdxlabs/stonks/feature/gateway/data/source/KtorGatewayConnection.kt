package com.rdxlabs.stonks.feature.gateway.data.source

import com.rdxlabs.stonks.feature.gateway.data.dto.UserDto
import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolDecoder
import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolMessage
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class KtorGatewayConnection(
    private val session: DefaultClientWebSocketSession,
    private val currentUser: UserDto,
    private val decoder: GatewayProtocolDecoder,
) : GatewayConnection {
    override val messages: Flow<GatewayProtocolMessage> = flow {
        for (frame in session.incoming) {
            val text = when (frame) {
                is Frame.Text -> frame.readText()
                is Frame.Binary -> frame.data.decodeToString()
                is Frame.Close -> return@flow
                else -> continue
            }
            decoder.decode(text).forEach { message ->
                emit(if (message is GatewayProtocolMessage.Ready) message.copy(currentUser = currentUser) else message)
            }
        }
    }

    override suspend fun setTyping(channelId: String, typing: Boolean) {
        val command = buildJsonObject {
            put("type", if (typing) "BeginTyping" else "EndTyping")
            put("channel", channelId)
        }
        session.send(Frame.Text(command.toString()))
    }

    override suspend fun close() {
        session.close()
    }
}

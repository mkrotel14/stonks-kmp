package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.gateway.data.dto.ReadyPayloadDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UserDto
import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolMessage

internal object GatewayRepositoryFixtures {
    fun deployment(api: String = "https://chat.example.com/api"): Deployment = Deployment(
        url = "https://chat.example.com",
        displayName = "chat.example.com",
        official = false,
        apiVersion = "1.0.0",
        capabilities = DeploymentCapabilities(
            emailVerification = false,
            inviteOnly = false,
            captcha = CaptchaConfiguration(false, null),
            attachmentSizeLimit = 20_000_000,
        ),
        endpoints = DeploymentEndpoints(
            api = api,
            websocket = "wss://chat.example.com/ws",
            autumn = null,
            january = null,
            gifbox = null,
            livekitEnabled = true,
        ),
    )

    fun ready(userId: String = "current-user"): GatewayProtocolMessage.Ready = GatewayProtocolMessage.Ready(
        payload = ReadyPayloadDto(
            users = emptyList(),
            servers = emptyList(),
            channels = emptyList(),
            members = emptyList(),
            unreads = emptyList(),
            voiceStates = emptyList(),
        ),
        currentUser = UserDto(id = userId, username = "alice"),
    )
}

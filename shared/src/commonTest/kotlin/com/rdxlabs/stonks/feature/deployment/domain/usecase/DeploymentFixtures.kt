package com.rdxlabs.stonks.feature.deployment.domain.usecase

import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints

internal object DeploymentFixtures {
    fun deployment(apiVersion: String): Deployment = Deployment(
        url = "https://chat.example.com",
        displayName = "chat.example.com",
        official = false,
        apiVersion = apiVersion,
        capabilities = DeploymentCapabilities(
            emailVerification = false,
            inviteOnly = false,
            captcha = CaptchaConfiguration(false, null),
            attachmentSizeLimit = 20_000_000,
        ),
        endpoints = DeploymentEndpoints(
            api = "https://chat.example.com/api",
            websocket = "wss://chat.example.com/ws",
            autumn = null,
            january = null,
            gifbox = "https://chat.example.com/gifbox",
            livekitEnabled = false,
        ),
    )
}

package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints

internal object AuthenticationFixtures {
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
}

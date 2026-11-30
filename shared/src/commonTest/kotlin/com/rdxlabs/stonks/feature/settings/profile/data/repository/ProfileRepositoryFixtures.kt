package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints

internal object ProfileRepositoryFixtures {
    fun deployment(autumn: String? = "https://autumn.example"): Deployment = Deployment(
        url = "https://chat.example",
        displayName = "Chat",
        official = false,
        apiVersion = "1.0.0",
        capabilities = DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 20_000_000),
        endpoints = DeploymentEndpoints(
            api = "https://chat.example/api",
            websocket = "wss://chat.example/ws",
            autumn = autumn,
            january = null,
            gifbox = null,
            livekitEnabled = false,
        ),
    )
}

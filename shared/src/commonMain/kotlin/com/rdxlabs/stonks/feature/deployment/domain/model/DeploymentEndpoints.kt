package com.rdxlabs.stonks.feature.deployment.domain.model

public data class DeploymentEndpoints(
    val api: String,
    val websocket: String,
    val autumn: String?,
    val january: String?,
    val gifbox: String?,
    val livekitEnabled: Boolean,
)

package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredDeploymentEndpointsDto(
    val api: String,
    val websocket: String,
    val autumn: String? = null,
    val january: String? = null,
    val gifbox: String? = null,
    val livekitEnabled: Boolean,
)

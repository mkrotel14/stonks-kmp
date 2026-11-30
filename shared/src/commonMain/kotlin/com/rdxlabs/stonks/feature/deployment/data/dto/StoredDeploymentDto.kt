package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredDeploymentDto(
    val url: String,
    val displayName: String,
    val official: Boolean,
    val apiVersion: String,
    val capabilities: StoredDeploymentCapabilitiesDto,
    val endpoints: StoredDeploymentEndpointsDto,
)

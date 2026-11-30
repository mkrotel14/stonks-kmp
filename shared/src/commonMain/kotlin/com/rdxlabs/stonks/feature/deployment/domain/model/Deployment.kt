package com.rdxlabs.stonks.feature.deployment.domain.model

public data class Deployment(
    val url: String,
    val displayName: String,
    val official: Boolean,
    val apiVersion: String,
    val capabilities: DeploymentCapabilities,
    val endpoints: DeploymentEndpoints,
)

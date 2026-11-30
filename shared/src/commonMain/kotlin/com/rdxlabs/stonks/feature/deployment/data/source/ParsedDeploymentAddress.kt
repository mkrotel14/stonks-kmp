package com.rdxlabs.stonks.feature.deployment.data.source

internal data class ParsedDeploymentAddress(
    val origin: String,
    val host: String,
    val apiCandidates: List<String>,
)

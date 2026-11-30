package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ServiceFeatureDto(
    val url: String? = null,
)

package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class CaptchaFeatureDto(
    val enabled: Boolean = false,
    val key: String? = null,
)

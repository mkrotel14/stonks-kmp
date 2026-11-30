package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredCaptchaConfigurationDto(
    val enabled: Boolean,
    val siteKey: String? = null,
)

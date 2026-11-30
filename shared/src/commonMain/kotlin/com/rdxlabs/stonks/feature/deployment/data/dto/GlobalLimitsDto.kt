package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class GlobalLimitsDto(
    @SerialName("body_limit_size") val bodyLimitSize: Long? = null,
)

package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class DeploymentLimitsDto(
    @SerialName("new_user") val newUser: LimitTierDto? = null,
    val default: LimitTierDto? = null,
    val global: GlobalLimitsDto? = null,
)

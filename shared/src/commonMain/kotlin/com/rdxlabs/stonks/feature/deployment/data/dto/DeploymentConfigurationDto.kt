package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class DeploymentConfigurationDto(
    val revolt: String? = null,
    val ws: String? = null,
    val features: DeploymentFeaturesDto = DeploymentFeaturesDto(),
    val limits: DeploymentLimitsDto = DeploymentLimitsDto(),
)

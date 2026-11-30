package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class DeploymentFeaturesDto(
    val email: Boolean = false,
    @SerialName("invite_only") val inviteOnly: Boolean = false,
    val captcha: CaptchaFeatureDto? = null,
    val autumn: ServiceFeatureDto? = null,
    val january: ServiceFeatureDto? = null,
    val gifbox: ServiceFeatureDto? = null,
    val livekit: ToggleFeatureDto? = null,
)

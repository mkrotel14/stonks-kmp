package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredDeploymentCapabilitiesDto(
    val emailVerification: Boolean,
    val inviteOnly: Boolean,
    val captcha: StoredCaptchaConfigurationDto,
    val attachmentSizeLimit: Long,
)

package com.rdxlabs.stonks.feature.deployment.domain.model

public data class DeploymentCapabilities(
    val emailVerification: Boolean,
    val inviteOnly: Boolean,
    val captcha: CaptchaConfiguration,
    val attachmentSizeLimit: Long,
)

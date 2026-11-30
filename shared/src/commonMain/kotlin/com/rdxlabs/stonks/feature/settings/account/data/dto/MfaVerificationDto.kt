package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MfaVerificationDto(
    val password: String? = null,
    @SerialName("recovery_code") val recoveryCode: String? = null,
    @SerialName("totp_code") val totpCode: String? = null,
)

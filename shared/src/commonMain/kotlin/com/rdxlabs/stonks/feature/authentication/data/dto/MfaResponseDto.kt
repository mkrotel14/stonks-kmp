package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MfaResponseDto(
    val password: String? = null,
    @SerialName("recovery_code") val recoveryCode: String? = null,
    @SerialName("totp_code") val totpCode: String? = null,
)

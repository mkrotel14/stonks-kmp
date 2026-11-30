package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MfaLoginRequestDto(
    @SerialName("mfa_ticket") val ticket: String,
    @SerialName("mfa_response") val response: MfaResponseDto,
    @SerialName("friendly_name") val friendlyName: String,
)

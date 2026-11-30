package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PasswordLoginRequestDto(
    val email: String,
    val password: String,
    @SerialName("friendly_name") val friendlyName: String,
)

package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ChangeEmailRequestDto(
    val email: String,
    @SerialName("current_password") val currentPassword: String,
)

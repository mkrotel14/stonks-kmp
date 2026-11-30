package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ChangePasswordRequestDto(
    val password: String,
    @SerialName("current_password") val currentPassword: String,
)

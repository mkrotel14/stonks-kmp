package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PasswordResetRequestDto(
    val token: String,
    val password: String,
    @SerialName("remove_sessions") val removeSessions: Boolean,
)

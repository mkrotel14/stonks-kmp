package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class LoginResponseDto(
    val result: String? = null,
    val ticket: String? = null,
    @SerialName("allowed_methods") val allowedMethods: List<String> = emptyList(),
    @SerialName("_id") val sessionId: String? = null,
    val token: String? = null,
)

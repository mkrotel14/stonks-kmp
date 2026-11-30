package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class AuthenticationErrorDto(
    val type: String? = null,
    val error: String? = null,
    val message: String? = null,
)

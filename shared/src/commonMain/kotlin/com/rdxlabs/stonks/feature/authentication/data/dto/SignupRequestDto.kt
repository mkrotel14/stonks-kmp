package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class SignupRequestDto(
    val email: String,
    val password: String,
    val invite: String? = null,
    val captcha: String? = null,
)

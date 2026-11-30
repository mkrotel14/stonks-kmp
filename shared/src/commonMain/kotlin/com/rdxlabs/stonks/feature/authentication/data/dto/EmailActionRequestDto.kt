package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class EmailActionRequestDto(
    val email: String,
    val captcha: String? = null,
)

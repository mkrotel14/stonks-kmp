package com.rdxlabs.stonks.feature.authentication.domain.model

public data class AccountEmailRequest(
    val email: String,
    val captcha: String? = null,
)

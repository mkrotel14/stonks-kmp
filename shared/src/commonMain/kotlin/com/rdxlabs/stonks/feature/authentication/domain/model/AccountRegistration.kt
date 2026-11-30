package com.rdxlabs.stonks.feature.authentication.domain.model

public data class AccountRegistration(
    val email: String,
    val password: String,
    val invite: String? = null,
    val captcha: String? = null,
)

package com.rdxlabs.stonks.feature.authentication.domain.model

public data class PasswordResetConfirmation(
    val token: String,
    val password: String,
    val removeSessions: Boolean,
)

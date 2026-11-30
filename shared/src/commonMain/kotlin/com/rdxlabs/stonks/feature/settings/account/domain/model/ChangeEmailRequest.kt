package com.rdxlabs.stonks.feature.settings.account.domain.model

public class ChangeEmailRequest(
    public val email: String,
    public val currentPassword: String,
) {
    override fun toString(): String = "ChangeEmailRequest(email=$email, currentPassword=[REDACTED])"
}

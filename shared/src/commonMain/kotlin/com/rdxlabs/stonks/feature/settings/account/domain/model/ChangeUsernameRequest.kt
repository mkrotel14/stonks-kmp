package com.rdxlabs.stonks.feature.settings.account.domain.model

public class ChangeUsernameRequest(
    public val username: String,
    public val currentPassword: String,
) {
    override fun toString(): String = "ChangeUsernameRequest(username=$username, currentPassword=[REDACTED])"
}

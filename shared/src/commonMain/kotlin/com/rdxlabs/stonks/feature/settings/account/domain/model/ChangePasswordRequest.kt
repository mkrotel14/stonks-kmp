package com.rdxlabs.stonks.feature.settings.account.domain.model

public class ChangePasswordRequest(
    public val newPassword: String,
    public val currentPassword: String,
) {
    override fun toString(): String = "ChangePasswordRequest(newPassword=[REDACTED], currentPassword=[REDACTED])"
}

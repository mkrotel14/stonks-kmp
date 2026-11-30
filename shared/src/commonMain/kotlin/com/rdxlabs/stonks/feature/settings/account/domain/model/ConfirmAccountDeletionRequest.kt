package com.rdxlabs.stonks.feature.settings.account.domain.model

public class ConfirmAccountDeletionRequest(
    public val token: String,
) {
    override fun toString(): String = "ConfirmAccountDeletionRequest(token=[REDACTED])"
}

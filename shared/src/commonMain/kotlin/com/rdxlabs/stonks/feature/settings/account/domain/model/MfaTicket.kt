package com.rdxlabs.stonks.feature.settings.account.domain.model

public class MfaTicket(
    public val token: String,
) {
    override fun toString(): String = "MfaTicket(token=[REDACTED])"
}

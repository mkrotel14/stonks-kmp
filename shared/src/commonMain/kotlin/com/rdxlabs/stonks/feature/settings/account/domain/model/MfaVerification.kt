package com.rdxlabs.stonks.feature.settings.account.domain.model

public sealed interface MfaVerification {
    public class Password(public val value: String) : MfaVerification {
        override fun toString(): String = "MfaVerification.Password(value=[REDACTED])"
    }

    public class Totp(public val code: String) : MfaVerification {
        override fun toString(): String = "MfaVerification.Totp(code=[REDACTED])"
    }

    public class Recovery(public val code: String) : MfaVerification {
        override fun toString(): String = "MfaVerification.Recovery(code=[REDACTED])"
    }
}

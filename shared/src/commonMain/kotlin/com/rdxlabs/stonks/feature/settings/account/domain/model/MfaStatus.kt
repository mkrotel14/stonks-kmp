package com.rdxlabs.stonks.feature.settings.account.domain.model

public data class MfaStatus(
    val emailOtp: Boolean,
    val trustedHandover: Boolean,
    val emailMfa: Boolean,
    val totpMfa: Boolean,
    val securityKeyMfa: Boolean,
    val recoveryActive: Boolean,
)

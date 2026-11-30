package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MfaStatusDto(
    @SerialName("email_otp") val emailOtp: Boolean = false,
    @SerialName("trusted_handover") val trustedHandover: Boolean = false,
    @SerialName("email_mfa") val emailMfa: Boolean = false,
    @SerialName("totp_mfa") val totpMfa: Boolean = false,
    @SerialName("security_key_mfa") val securityKeyMfa: Boolean = false,
    @SerialName("recovery_active") val recoveryActive: Boolean = false,
)

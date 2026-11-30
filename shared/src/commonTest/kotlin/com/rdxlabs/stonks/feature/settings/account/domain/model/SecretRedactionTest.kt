package com.rdxlabs.stonks.feature.settings.account.domain.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecretRedactionTest {
    @Test
    fun publicSecretBearingModelsNeverRevealSecretsInToString() {
        val cases = listOf(
            ChangeUsernameRequest("Trader", currentPassword) to listOf(currentPassword),
            ChangeEmailRequest("new@example.com", currentPassword) to listOf(currentPassword),
            ChangePasswordRequest(newPassword, currentPassword) to listOf(newPassword, currentPassword),
            MfaVerification.Password(currentPassword) to listOf(currentPassword),
            MfaVerification.Totp(totpCode) to listOf(totpCode),
            MfaVerification.Recovery(recoveryCode) to listOf(recoveryCode),
            MfaTicket(mfaTicket) to listOf(mfaTicket),
            RecoveryCodes(listOf(recoveryCode)) to listOf(recoveryCode),
            ConfirmAccountDeletionRequest(deletionToken) to listOf(deletionToken),
            TotpSecret(totpSecret) to listOf(totpSecret),
        )

        cases.forEach { (model, secrets) ->
            val rendered = model.toString()
            assertTrue("[REDACTED]" in rendered, "${model::class.simpleName} must state that values are redacted")
            secrets.forEach { secret ->
                assertFalse(secret in rendered, "${model::class.simpleName} leaked a secret")
            }
        }
    }

    private companion object {
        const val currentPassword = "current-password-secret"
        const val newPassword = "new-password-secret"
        const val totpCode = "654321"
        const val recoveryCode = "abcde-fghjk"
        const val mfaTicket = "mfa-ticket-secret"
        const val deletionToken = "0123456789abcdefghijklmnopqrstuv"
        const val totpSecret = "JBSWY3DPEHPK3PXP"
    }
}

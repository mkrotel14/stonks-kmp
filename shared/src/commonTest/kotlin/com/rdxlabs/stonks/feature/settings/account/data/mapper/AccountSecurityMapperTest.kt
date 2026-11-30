package com.rdxlabs.stonks.feature.settings.account.data.mapper

import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountInfoDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaStatusDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaTicketDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.TotpSecretDto
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountMfaMethod
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

import kotlin.test.assertTrue

class AccountSecurityMapperTest {
    @Test
    fun mapsEveryRequestVariantToTheVerifiedSchema() {
        assertEquals("password1", AccountSecurityRequestMapper.mfa(MfaVerification.Password("password1")).password)
        assertEquals("123456", AccountSecurityRequestMapper.mfa(MfaVerification.Totp("123456")).totpCode)
        assertEquals(
            "abcde-fghjk",
            AccountSecurityRequestMapper.mfa(MfaVerification.Recovery("abcde-fghjk")).recoveryCode
        )
        assertEquals("123456", AccountSecurityRequestMapper.totp("123456").totpCode)

        val username = AccountSecurityRequestMapper.username(ChangeUsernameRequest("Trader", "password1"))
        assertEquals("Trader", username.username)
        assertEquals("password1", username.password)
        val email = AccountSecurityRequestMapper.email(ChangeEmailRequest("new@example.com", "password1"))
        assertEquals("new@example.com", email.email)
        assertEquals("password1", email.currentPassword)
        val password = AccountSecurityRequestMapper.password(ChangePasswordRequest("password2", "password1"))
        assertEquals("password2", password.password)
        assertEquals("password1", password.currentPassword)
        assertEquals(
            "0123456789abcdefghijklmnopqrstuv",
            AccountSecurityRequestMapper.deletionConfirmation(
                ConfirmAccountDeletionRequest("0123456789abcdefghijklmnopqrstuv"),
            ).token,
        )
    }

    @Test
    fun mapsAllResponseModelsWithoutLeakingExtraTicketFields() {
        assertEquals(
            "account1",
            AccountSecurityResponseMapper.account(AccountInfoDto("account1", "user@example.com")).id
        )
        val status = AccountSecurityResponseMapper.status(MfaStatusDto(totpMfa = true, recoveryActive = true))
        assertTrue(status.totpMfa)
        assertTrue(status.recoveryActive)
        assertFalse(status.emailMfa)
        assertEquals(
            listOf(AccountMfaMethod.PASSWORD, AccountMfaMethod.RECOVERY_CODE, AccountMfaMethod.TOTP),
            AccountSecurityResponseMapper.methods(listOf("Password", "Recovery", "Totp")),
        )
        val ticket = AccountSecurityResponseMapper.ticket(
            MfaTicketDto("ticket1", "account1", "secret-ticket", true, false, "123456"),
        )
        assertEquals("secret-ticket", ticket.token)
        assertEquals(
            listOf("12345-67890", "abcde-fghjk"),
            AccountSecurityResponseMapper.recoveryCodes(listOf("12345-67890", "abcde-fghjk")).values,
        )
        assertEquals(
            "JBSWY3DPEHPK3PXP",
            AccountSecurityResponseMapper.totpSecret(TotpSecretDto("JBSWY3DPEHPK3PXP")).value,
        )
    }

    @Test
    fun rejectsUnknownMethodsMalformedIdsUnvalidatedTicketsAndInvalidSecrets() {
        assertFailsWith<IllegalStateException> { AccountSecurityResponseMapper.methods(listOf("WebAuthn")) }
        assertFailsWith<IllegalArgumentException> {
            AccountSecurityResponseMapper.account(AccountInfoDto("bad/id", "user@example.com"))
        }
        assertFailsWith<IllegalArgumentException> {
            AccountSecurityResponseMapper.ticket(MfaTicketDto("ticket1", "account1", "token", false, false))
        }
        assertFailsWith<IllegalArgumentException> {
            AccountSecurityResponseMapper.recoveryCodes(listOf("abcde-fghjk", "abcde-fghjk"))
        }
        assertFailsWith<IllegalArgumentException> {
            AccountSecurityResponseMapper.totpSecret(TotpSecretDto("not a base32 secret"))
        }
    }
}

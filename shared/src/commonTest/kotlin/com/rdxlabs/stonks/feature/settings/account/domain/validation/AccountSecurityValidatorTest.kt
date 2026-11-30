package com.rdxlabs.stonks.feature.settings.account.domain.validation

import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AccountSecurityValidatorTest {
    @Test
    fun acceptsBackendCompatibleValues() {
        assertTrue(AccountSecurityValidator.validateUsername("Åda_42.-").isEmpty())
        assertTrue(AccountSecurityValidator.validateEmail("user+tag@example.com").isEmpty())
        assertTrue(AccountSecurityValidator.validatePassword("password").isEmpty())
        assertTrue(AccountSecurityValidator.validateTotpCode("012345").isEmpty())
        assertTrue(AccountSecurityValidator.validateRecoveryCode("abcde-fghjk").isEmpty())
        assertTrue(AccountSecurityValidator.validate(MfaTicket("ticket-token")).isEmpty())
        assertTrue(AccountSecurityValidator.validateId("01HZX9ABC123").isEmpty())
        assertTrue(
            AccountSecurityValidator.validate(
                ConfirmAccountDeletionRequest("0123456789abcdefghijklmnopqrstuv"),
            ).isEmpty(),
        )
    }

    @Test
    fun rejectsBoundaryAndCharacterViolations() {
        assertEquals("username", AccountSecurityValidator.validateUsername("a").single().field)
        assertEquals("username", AccountSecurityValidator.validateUsername("bad name").single().field)
        assertEquals("email", AccountSecurityValidator.validateEmail("user@localhost").single().field)
        assertEquals("password", AccountSecurityValidator.validatePassword("1234567").single().field)
        assertEquals("totpCode", AccountSecurityValidator.validateTotpCode("１２３４５６").single().field)
        assertEquals("recoveryCode", AccountSecurityValidator.validateRecoveryCode("abcdi-fghjk").single().field)
        assertEquals("ticket", AccountSecurityValidator.validate(MfaTicket("has space")).single().field)
        assertEquals("id", AccountSecurityValidator.validateId("bad/id").single().field)
        assertEquals(
            "token",
            AccountSecurityValidator.validate(ConfirmAccountDeletionRequest("short")).single().field,
        )
    }

    @Test
    fun validatesEveryRequestAndMfaVariant() {
        assertTrue(AccountSecurityValidator.validate(ChangeUsernameRequest("Trader", "password1")).isEmpty())
        assertTrue(AccountSecurityValidator.validate(ChangeEmailRequest("new@example.com", "password1")).isEmpty())
        assertTrue(AccountSecurityValidator.validate(ChangePasswordRequest("password2", "password1")).isEmpty())
        assertTrue(AccountSecurityValidator.validate(MfaVerification.Password("password1")).isEmpty())
        assertTrue(AccountSecurityValidator.validate(MfaVerification.Totp("123456")).isEmpty())
        assertTrue(AccountSecurityValidator.validate(MfaVerification.Recovery("abcde-fghjk")).isEmpty())

        val samePassword = AccountSecurityValidator.validate(ChangePasswordRequest("password1", "password1"))
        assertEquals("newPassword", samePassword.single().field)
        assertEquals(
            "currentPassword",
            AccountSecurityValidator.validate(ChangeEmailRequest("bad", "short")).last().field
        )
    }
}

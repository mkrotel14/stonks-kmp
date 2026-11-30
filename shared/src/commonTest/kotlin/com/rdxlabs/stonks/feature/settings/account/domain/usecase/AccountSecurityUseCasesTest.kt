package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.account.data.repository.AccountSecurityFixtures
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AccountSecurityUseCasesTest {
    private val deployment = AccountSecurityFixtures.deployment()
    private val ticket = MfaTicket("mfa-ticket")

    @Test
    fun everyUseCaseDelegatesValidInputExactlyOnce() = runTest {
        val repository = FakeAccountSecurityRepository()

        GetAccountInfoUseCase(repository)(deployment)
        GetMfaStatusUseCase(repository)(deployment)
        GetMfaMethodsUseCase(repository)(deployment)
        AcquireMfaTicketUseCase(repository)(deployment, MfaVerification.Password("password1"))
        ViewRecoveryCodesUseCase(repository)(deployment, ticket)
        RegenerateRecoveryCodesUseCase(repository)(deployment, ticket)
        GenerateTotpSecretUseCase(repository)(deployment, ticket)
        EnableTotpUseCase(repository)(deployment, "123456")
        DisableTotpUseCase(repository)(deployment, ticket)
        ChangeUsernameUseCase(repository)(deployment, ChangeUsernameRequest("Trader", "password1"))
        ChangeEmailUseCase(repository)(deployment, ChangeEmailRequest("new@example.com", "password1"), ticket)
        ChangePasswordUseCase(repository)(deployment, ChangePasswordRequest("password2", "password1"), ticket)
        DisableAccountUseCase(repository)(deployment, ticket)
        RequestAccountDeletionUseCase(repository)(deployment, ticket)
        ConfirmAccountDeletionUseCase(repository)(
            deployment,
            ConfirmAccountDeletionRequest("0123456789abcdefghijklmnopqrstuv"),
        )

        assertEquals(
            listOf(
                "account", "status", "methods", "ticket", "viewRecovery", "regenerateRecovery", "generateTotp",
                "enableTotp", "disableTotp", "username", "email", "password", "disableAccount", "deleteAccount",
                "confirmDeletion",
            ),
            repository.calls,
        )
    }

    @Test
    fun everyValidatedUseCaseRejectsInvalidInputBeforeRepositoryAccess() = runTest {
        val repository = FakeAccountSecurityRepository()
        val failures = listOf(
            AcquireMfaTicketUseCase(repository)(deployment, MfaVerification.Password("short")),
            AcquireMfaTicketUseCase(repository)(deployment, MfaVerification.Totp("12345x")),
            AcquireMfaTicketUseCase(repository)(deployment, MfaVerification.Recovery("invalid")),
            ViewRecoveryCodesUseCase(repository)(deployment, MfaTicket("bad ticket")),
            RegenerateRecoveryCodesUseCase(repository)(deployment, MfaTicket("bad ticket")),
            GenerateTotpSecretUseCase(repository)(deployment, MfaTicket("bad ticket")),
            EnableTotpUseCase(repository)(deployment, "１２３４５６"),
            DisableTotpUseCase(repository)(deployment, MfaTicket("bad ticket")),
            ChangeUsernameUseCase(repository)(deployment, ChangeUsernameRequest("x", "short")),
            ChangeEmailUseCase(repository)(deployment, ChangeEmailRequest("bad", "short"), MfaTicket("bad ticket")),
            ChangePasswordUseCase(repository)(
                deployment,
                ChangePasswordRequest("samepass", "samepass"),
                MfaTicket("bad ticket")
            ),
            DisableAccountUseCase(repository)(deployment, MfaTicket("bad ticket")),
            RequestAccountDeletionUseCase(repository)(deployment, MfaTicket("bad ticket")),
            ConfirmAccountDeletionUseCase(repository)(deployment, ConfirmAccountDeletionRequest("short")),
        )

        failures.forEach { result ->
            assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(result).error.code)
        }
        assertEquals(emptyList(), repository.calls)
    }

    @Test
    fun optionalMfaTicketIsNotRequiredForEmailOrPasswordChanges() = runTest {
        val repository = FakeAccountSecurityRepository()

        ChangeEmailUseCase(repository)(deployment, ChangeEmailRequest("new@example.com", "password1"))
        ChangePasswordUseCase(repository)(deployment, ChangePasswordRequest("password2", "password1"))

        assertEquals(listOf("email", "password"), repository.calls)
    }
}

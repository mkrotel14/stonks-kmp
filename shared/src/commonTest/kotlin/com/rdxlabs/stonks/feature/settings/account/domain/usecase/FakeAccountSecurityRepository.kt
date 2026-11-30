package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountInfo
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountMfaMethod
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaStatus
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import com.rdxlabs.stonks.feature.settings.account.domain.model.RecoveryCodes
import com.rdxlabs.stonks.feature.settings.account.domain.model.TotpSecret
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository

internal class FakeAccountSecurityRepository : AccountSecurityRepository {
    val calls = mutableListOf<String>()

    override suspend fun getAccountInfo(deployment: Deployment): OperationResult<AccountInfo> = result(
        "account",
        AccountInfo("account1", "user@example.com"),
    )

    override suspend fun getMfaStatus(deployment: Deployment): OperationResult<MfaStatus> = result(
        "status",
        MfaStatus(false, false, false, true, false, true),
    )

    override suspend fun getMfaMethods(deployment: Deployment): OperationResult<List<AccountMfaMethod>> =
        result("methods", listOf(AccountMfaMethod.TOTP))

    override suspend fun acquireMfaTicket(
        deployment: Deployment,
        verification: MfaVerification,
    ): OperationResult<MfaTicket> = result("ticket", MfaTicket("mfa-ticket"))

    override suspend fun viewRecoveryCodes(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<RecoveryCodes> = result("viewRecovery", RecoveryCodes(listOf("abcde-fghjk")))

    override suspend fun regenerateRecoveryCodes(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<RecoveryCodes> = result("regenerateRecovery", RecoveryCodes(listOf("12345-67890")))

    override suspend fun generateTotpSecret(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<TotpSecret> = result("generateTotp", TotpSecret("JBSWY3DPEHPK3PXP"))

    override suspend fun enableTotp(deployment: Deployment, code: String): OperationResult<Unit> =
        result("enableTotp", Unit)

    override suspend fun disableTotp(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit> =
        result("disableTotp", Unit)

    override suspend fun changeUsername(
        deployment: Deployment,
        request: ChangeUsernameRequest,
    ): OperationResult<Unit> = result("username", Unit)

    override suspend fun changeEmail(
        deployment: Deployment,
        request: ChangeEmailRequest,
        ticket: MfaTicket?,
    ): OperationResult<Unit> = result("email", Unit)

    override suspend fun changePassword(
        deployment: Deployment,
        request: ChangePasswordRequest,
        ticket: MfaTicket?,
    ): OperationResult<Unit> = result("password", Unit)

    override suspend fun disableAccount(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit> =
        result("disableAccount", Unit)

    override suspend fun requestAccountDeletion(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit> =
        result("deleteAccount", Unit)

    override suspend fun confirmAccountDeletion(
        deployment: Deployment,
        request: ConfirmAccountDeletionRequest,
    ): OperationResult<Unit> = result("confirmDeletion", Unit)

    private fun <T> result(name: String, value: T): OperationResult<T> {
        calls += name
        return OperationResult.Success(value)
    }
}

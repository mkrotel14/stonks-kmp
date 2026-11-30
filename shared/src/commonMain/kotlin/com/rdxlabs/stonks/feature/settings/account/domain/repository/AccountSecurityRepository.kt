package com.rdxlabs.stonks.feature.settings.account.domain.repository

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

public interface AccountSecurityRepository {
    public suspend fun getAccountInfo(deployment: Deployment): OperationResult<AccountInfo>
    public suspend fun getMfaStatus(deployment: Deployment): OperationResult<MfaStatus>
    public suspend fun getMfaMethods(deployment: Deployment): OperationResult<List<AccountMfaMethod>>
    public suspend fun acquireMfaTicket(
        deployment: Deployment,
        verification: MfaVerification
    ): OperationResult<MfaTicket>

    public suspend fun viewRecoveryCodes(deployment: Deployment, ticket: MfaTicket): OperationResult<RecoveryCodes>
    public suspend fun regenerateRecoveryCodes(
        deployment: Deployment,
        ticket: MfaTicket
    ): OperationResult<RecoveryCodes>

    public suspend fun generateTotpSecret(deployment: Deployment, ticket: MfaTicket): OperationResult<TotpSecret>
    public suspend fun enableTotp(deployment: Deployment, code: String): OperationResult<Unit>
    public suspend fun disableTotp(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit>
    public suspend fun changeUsername(deployment: Deployment, request: ChangeUsernameRequest): OperationResult<Unit>
    public suspend fun changeEmail(
        deployment: Deployment,
        request: ChangeEmailRequest,
        ticket: MfaTicket? = null,
    ): OperationResult<Unit>

    public suspend fun changePassword(
        deployment: Deployment,
        request: ChangePasswordRequest,
        ticket: MfaTicket? = null,
    ): OperationResult<Unit>

    public suspend fun disableAccount(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit>
    public suspend fun requestAccountDeletion(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit>
    public suspend fun confirmAccountDeletion(
        deployment: Deployment,
        request: ConfirmAccountDeletionRequest,
    ): OperationResult<Unit>
}

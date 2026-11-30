package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

public class AcquireMfaTicketUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(
        deployment: Deployment,
        verification: MfaVerification,
    ): OperationResult<MfaTicket> {
        val issues = AccountSecurityValidator.validate(verification)
        return if (issues.isEmpty()) repository.acquireMfaTicket(deployment, verification)
        else AccountSecurityUseCaseValidation.failure(issues)
    }
}

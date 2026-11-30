package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.RecoveryCodes
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

public class RegenerateRecoveryCodesUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(deployment: Deployment, ticket: MfaTicket): OperationResult<RecoveryCodes> {
        val issues = AccountSecurityValidator.validate(ticket)
        return if (issues.isEmpty()) repository.regenerateRecoveryCodes(deployment, ticket)
        else AccountSecurityUseCaseValidation.failure(issues)
    }
}

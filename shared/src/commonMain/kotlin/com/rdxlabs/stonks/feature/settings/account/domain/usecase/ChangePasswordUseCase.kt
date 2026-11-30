package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

public class ChangePasswordUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(
        deployment: Deployment,
        request: ChangePasswordRequest,
        ticket: MfaTicket? = null,
    ): OperationResult<Unit> {
        val issues = AccountSecurityValidator.validate(request) +
                (ticket?.let(AccountSecurityValidator::validate).orEmpty())
        return if (issues.isEmpty()) repository.changePassword(deployment, request, ticket)
        else AccountSecurityUseCaseValidation.failure(issues)
    }
}

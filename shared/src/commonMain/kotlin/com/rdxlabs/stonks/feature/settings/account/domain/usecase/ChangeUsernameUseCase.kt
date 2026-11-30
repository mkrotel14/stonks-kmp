package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

public class ChangeUsernameUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(deployment: Deployment, request: ChangeUsernameRequest): OperationResult<Unit> {
        val issues = AccountSecurityValidator.validate(request)
        return if (issues.isEmpty()) repository.changeUsername(deployment, request)
        else AccountSecurityUseCaseValidation.failure(issues)
    }
}

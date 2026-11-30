package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

public class EnableTotpUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(deployment: Deployment, code: String): OperationResult<Unit> {
        val issues = AccountSecurityValidator.validateTotpCode(code)
        return if (issues.isEmpty()) repository.enableTotp(deployment, code)
        else AccountSecurityUseCaseValidation.failure(issues)
    }
}

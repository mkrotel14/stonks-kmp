package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

public class ConfirmAccountDeletionUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(
        deployment: Deployment,
        request: ConfirmAccountDeletionRequest,
    ): OperationResult<Unit> {
        val issues = AccountSecurityValidator.validate(request)
        return if (issues.isEmpty()) repository.confirmAccountDeletion(deployment, request)
        else AccountSecurityUseCaseValidation.failure(issues)
    }
}

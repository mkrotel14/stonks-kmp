package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountMfaMethod
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository

public class GetMfaMethodsUseCase(private val repository: AccountSecurityRepository) {
    public suspend operator fun invoke(deployment: Deployment): OperationResult<List<AccountMfaMethod>> =
        repository.getMfaMethods(deployment)
}

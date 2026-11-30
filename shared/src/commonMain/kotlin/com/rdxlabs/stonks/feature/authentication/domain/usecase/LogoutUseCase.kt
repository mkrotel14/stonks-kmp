package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class LogoutUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(deployment: Deployment): OperationResult<Unit> =
        repository.logout(deployment)
}

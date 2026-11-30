package com.rdxlabs.stonks.feature.deployment.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository

public class ClearDeploymentUseCase(
    private val repository: DeploymentRepository,
) {
    public suspend operator fun invoke(): OperationResult<Unit> = repository.clear()
}

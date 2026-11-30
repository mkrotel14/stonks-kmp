package com.rdxlabs.stonks.feature.deployment.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository

public class SaveDeploymentUseCase(
    private val repository: DeploymentRepository,
) {
    public suspend operator fun invoke(deployment: Deployment): OperationResult<Unit> =
        repository.save(deployment)
}

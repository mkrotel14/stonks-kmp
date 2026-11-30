package com.rdxlabs.stonks.feature.deployment.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public interface DeploymentRepository {
    public suspend fun discover(address: String): OperationResult<Deployment>

    public suspend fun loadSaved(): OperationResult<Deployment?>

    public suspend fun save(deployment: Deployment): OperationResult<Unit>

    public suspend fun clear(): OperationResult<Unit>
}

package com.rdxlabs.stonks.feature.deployment.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository

internal class FakeDeploymentRepository(
    private val savedResult: OperationResult<Deployment?>,
    private val discovered: OperationResult<Deployment>,
) : DeploymentRepository {
    constructor(saved: Deployment?, discovered: OperationResult<Deployment>) :
        this(OperationResult.Success(saved), discovered)

    var saved: Deployment? = null
        private set

    override suspend fun discover(address: String): OperationResult<Deployment> = discovered

    override suspend fun loadSaved(): OperationResult<Deployment?> = savedResult

    override suspend fun save(deployment: Deployment): OperationResult<Unit> {
        saved = deployment
        return OperationResult.Success(Unit)
    }

    override suspend fun clear(): OperationResult<Unit> = OperationResult.Success(Unit)
}

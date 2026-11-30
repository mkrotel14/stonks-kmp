package com.rdxlabs.stonks.feature.deployment.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.data.source.DeploymentLocalDataSource
import com.rdxlabs.stonks.feature.deployment.data.source.DeploymentRemoteDataSource
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository

internal class DefaultDeploymentRepository(
    private val remoteDataSource: DeploymentRemoteDataSource,
    private val localDataSource: DeploymentLocalDataSource,
) : DeploymentRepository {
    override suspend fun discover(address: String): OperationResult<Deployment> =
        remoteDataSource.discover(address)

    override suspend fun loadSaved(): OperationResult<Deployment?> = storageOperation {
        localDataSource.load()
    }

    override suspend fun save(deployment: Deployment): OperationResult<Unit> = storageOperation {
        localDataSource.save(deployment)
    }

    override suspend fun clear(): OperationResult<Unit> = storageOperation {
        localDataSource.clear()
    }

    private suspend fun <T> storageOperation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                AppErrorCode.STORAGE_FAILURE,
                "The deployment selection could not be accessed.",
                retryable = true,
            ),
        )
    }
}

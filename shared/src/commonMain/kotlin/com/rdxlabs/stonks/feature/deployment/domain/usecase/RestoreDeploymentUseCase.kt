package com.rdxlabs.stonks.feature.deployment.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository

public class RestoreDeploymentUseCase(
    private val repository: DeploymentRepository,
) {
    public suspend operator fun invoke(): OperationResult<Deployment?> {
        val savedResult = repository.loadSaved()
        if (savedResult is OperationResult.Failure) return savedResult
        val saved = (savedResult as OperationResult.Success).value ?: return OperationResult.Success(null)

        return when (val refreshed = repository.discover(saved.url)) {
            is OperationResult.Success -> {
                when (val persisted = repository.save(refreshed.value)) {
                    is OperationResult.Success -> refreshed
                    is OperationResult.Failure -> persisted
                }
            }
            is OperationResult.Failure -> if (refreshed.error.code in offlineFallbackErrors) {
                OperationResult.Success(saved)
            } else {
                refreshed
            }
        }
    }

    private companion object {
        val offlineFallbackErrors: Set<AppErrorCode> = setOf(
            AppErrorCode.NETWORK_UNAVAILABLE,
            AppErrorCode.RATE_LIMITED,
            AppErrorCode.SERVER_FAILURE,
        )
    }
}

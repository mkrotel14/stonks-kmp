package com.rdxlabs.stonks.feature.deployment.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RestoreDeploymentUseCaseTest {
    @Test
    fun refreshesAndPersistsASavedDeployment() = runTest {
        val refreshed = DeploymentFixtures.deployment("2")
        val repository = FakeDeploymentRepository(
            saved = DeploymentFixtures.deployment("1"),
            discovered = OperationResult.Success(refreshed),
        )

        val result = RestoreDeploymentUseCase(repository)()

        assertEquals(refreshed, assertIs<OperationResult.Success<Deployment?>>(result).value)
        assertEquals(refreshed, repository.saved)
    }

    @Test
    fun usesAValidatedSavedDeploymentWhenOffline() = runTest {
        val saved = DeploymentFixtures.deployment("1")
        val repository = FakeDeploymentRepository(
            saved = saved,
            discovered = OperationResult.Failure(
                AppError(AppErrorCode.NETWORK_UNAVAILABLE, "Offline", retryable = true),
            ),
        )

        val result = RestoreDeploymentUseCase(repository)()

        assertEquals(saved, assertIs<OperationResult.Success<Deployment?>>(result).value)
    }

    @Test
    fun doesNotHideStructuralServerFailures() = runTest {
        val repository = FakeDeploymentRepository(
            saved = DeploymentFixtures.deployment("1"),
            discovered = OperationResult.Failure(
                AppError(AppErrorCode.INCOMPATIBLE_SERVER, "Invalid", retryable = false),
            ),
        )

        val result = RestoreDeploymentUseCase(repository)()

        assertEquals(AppErrorCode.INCOMPATIBLE_SERVER, assertIs<OperationResult.Failure>(result).error.code)
    }
}

package com.rdxlabs.stonks.feature.settings.sync.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.sync.domain.repository.SynchronizedSettingsRepository

public class SetSynchronizedSettingsUseCase(
    private val repository: SynchronizedSettingsRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        values: Map<String, String>,
        timestamp: Long? = null,
    ): OperationResult<Unit> = repository.set(deployment, values, timestamp)
}

package com.rdxlabs.stonks.feature.settings.sync.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingEntry
import com.rdxlabs.stonks.feature.settings.sync.domain.repository.SynchronizedSettingsRepository

public class FetchSynchronizedSettingsUseCase(
    private val repository: SynchronizedSettingsRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        keys: Set<String>,
    ): OperationResult<Map<String, SynchronizedSettingEntry>> = repository.fetch(deployment, keys)
}

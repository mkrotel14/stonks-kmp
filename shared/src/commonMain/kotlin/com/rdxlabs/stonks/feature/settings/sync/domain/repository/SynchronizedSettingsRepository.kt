package com.rdxlabs.stonks.feature.settings.sync.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingEntry

public interface SynchronizedSettingsRepository {
    public suspend fun fetch(
        deployment: Deployment,
        keys: Set<String>,
    ): OperationResult<Map<String, SynchronizedSettingEntry>>

    public suspend fun set(
        deployment: Deployment,
        values: Map<String, String>,
        timestamp: Long? = null,
    ): OperationResult<Unit>
}

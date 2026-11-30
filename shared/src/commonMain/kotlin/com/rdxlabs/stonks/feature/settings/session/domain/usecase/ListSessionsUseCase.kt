package com.rdxlabs.stonks.feature.settings.session.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository

public class ListSessionsUseCase(
    private val repository: SessionSettingsRepository,
) {
    public suspend operator fun invoke(deployment: Deployment): OperationResult<List<AccountSession>> =
        repository.list(deployment)
}

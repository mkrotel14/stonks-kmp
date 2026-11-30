package com.rdxlabs.stonks.feature.settings.session.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository

public class RenameSessionUseCase(
    private val repository: SessionSettingsRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        sessionId: String,
        name: String,
    ): OperationResult<AccountSession> = repository.rename(deployment, sessionId, name)
}

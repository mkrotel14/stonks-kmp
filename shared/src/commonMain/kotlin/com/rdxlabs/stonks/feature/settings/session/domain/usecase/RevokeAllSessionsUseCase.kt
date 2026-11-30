package com.rdxlabs.stonks.feature.settings.session.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.session.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository

public class RevokeAllSessionsUseCase(
    private val repository: SessionSettingsRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        revokeSelf: Boolean,
        ticket: MfaTicket,
    ): OperationResult<Unit> = repository.revokeAll(deployment, revokeSelf, ticket)
}

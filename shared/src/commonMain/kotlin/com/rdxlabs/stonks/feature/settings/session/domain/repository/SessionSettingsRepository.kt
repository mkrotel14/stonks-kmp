package com.rdxlabs.stonks.feature.settings.session.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession
import com.rdxlabs.stonks.feature.settings.session.domain.model.MfaTicket

public interface SessionSettingsRepository {
    public suspend fun list(deployment: Deployment): OperationResult<List<AccountSession>>

    public suspend fun rename(
        deployment: Deployment,
        sessionId: String,
        name: String,
    ): OperationResult<AccountSession>

    public suspend fun revoke(
        deployment: Deployment,
        sessionId: String,
        ticket: MfaTicket,
    ): OperationResult<Unit>

    public suspend fun revokeAll(
        deployment: Deployment,
        revokeSelf: Boolean,
        ticket: MfaTicket,
    ): OperationResult<Unit>
}

package com.rdxlabs.stonks.feature.settings.privacy.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser

public interface PrivacySettingsRepository {
    public suspend fun listBlockedUsers(deployment: Deployment): OperationResult<List<BlockedUser>>

    public suspend fun unblockUser(deployment: Deployment, userId: String): OperationResult<BlockedUser>
}

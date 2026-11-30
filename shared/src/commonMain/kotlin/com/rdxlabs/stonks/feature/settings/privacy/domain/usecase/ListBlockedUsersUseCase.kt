package com.rdxlabs.stonks.feature.settings.privacy.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.PrivacySettingsRepository

public class ListBlockedUsersUseCase(
    private val repository: PrivacySettingsRepository,
) {
    public suspend operator fun invoke(deployment: Deployment): OperationResult<List<BlockedUser>> =
        repository.listBlockedUsers(deployment)
}

package com.rdxlabs.stonks.feature.settings.profile.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.domain.repository.ProfileRepository

public class FetchProfileUseCase(
    private val repository: ProfileRepository,
) {
    public suspend operator fun invoke(deployment: Deployment, target: String): OperationResult<ProfileSnapshot> =
        repository.fetchProfile(deployment, target)
}

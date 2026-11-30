package com.rdxlabs.stonks.feature.settings.profile.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdateReceipt
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUploadProgress
import com.rdxlabs.stonks.feature.settings.profile.domain.repository.ProfileRepository

public class UpdateProfileUseCase(
    private val repository: ProfileRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        target: String,
        update: ProfileUpdate,
        progress: ProfileUploadProgress = ProfileUploadProgress.None,
    ): OperationResult<ProfileUpdateReceipt> = repository.updateProfile(deployment, target, update, progress)
}

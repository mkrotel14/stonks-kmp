package com.rdxlabs.stonks.feature.settings.profile.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdateReceipt
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUploadProgress

public interface ProfileRepository {
    public suspend fun fetchProfile(deployment: Deployment, target: String): OperationResult<ProfileSnapshot>

    /**
     * Uploads selected images before PATCHing the profile. Cross-service upload and PATCH operations are not atomic;
     * an upload can remain in Autumn when a later upload or the PATCH fails.
     */
    public suspend fun updateProfile(
        deployment: Deployment,
        target: String,
        update: ProfileUpdate,
        progress: ProfileUploadProgress = ProfileUploadProgress.None,
    ): OperationResult<ProfileUpdateReceipt>
}

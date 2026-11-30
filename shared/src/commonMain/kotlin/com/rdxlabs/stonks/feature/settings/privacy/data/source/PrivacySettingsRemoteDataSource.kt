package com.rdxlabs.stonks.feature.settings.privacy.data.source

import com.rdxlabs.stonks.feature.settings.privacy.data.dto.PrivacyUserDto

internal interface PrivacySettingsRemoteDataSource {
    suspend fun fetchCurrentUser(apiUrl: String, token: String): PrivacyUserDto

    suspend fun fetchUser(apiUrl: String, token: String, userId: String): PrivacyUserDto

    suspend fun unblockUser(apiUrl: String, token: String, userId: String): PrivacyUserDto
}

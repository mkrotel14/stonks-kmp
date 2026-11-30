package com.rdxlabs.stonks.feature.settings.privacy.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.settings.privacy.data.source.KtorPrivacySettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.PrivacySettingsRepository

public object PrivacySettingsRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): PrivacySettingsRepository = DefaultPrivacySettingsRepository(
        remoteDataSource = KtorPrivacySettingsRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

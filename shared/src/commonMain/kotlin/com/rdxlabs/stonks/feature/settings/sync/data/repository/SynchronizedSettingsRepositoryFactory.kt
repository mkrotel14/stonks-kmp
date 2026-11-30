package com.rdxlabs.stonks.feature.settings.sync.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.settings.sync.data.source.KtorSynchronizedSettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.sync.domain.repository.SynchronizedSettingsRepository

public object SynchronizedSettingsRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): SynchronizedSettingsRepository =
        DefaultSynchronizedSettingsRepository(
            remoteDataSource = KtorSynchronizedSettingsRemoteDataSource(HttpClientFactory.create()),
            sessionStore = sessionStore,
        )
}

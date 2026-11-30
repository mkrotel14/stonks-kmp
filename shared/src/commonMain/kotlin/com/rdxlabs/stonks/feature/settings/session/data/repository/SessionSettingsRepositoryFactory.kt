package com.rdxlabs.stonks.feature.settings.session.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.settings.session.data.source.KtorSessionSettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository

public object SessionSettingsRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): SessionSettingsRepository = DefaultSessionSettingsRepository(
        remoteDataSource = KtorSessionSettingsRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

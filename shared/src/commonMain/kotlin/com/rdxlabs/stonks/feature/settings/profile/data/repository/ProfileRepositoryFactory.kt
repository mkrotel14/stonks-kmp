package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.settings.profile.data.source.KtorProfileRemoteDataSource
import com.rdxlabs.stonks.feature.settings.profile.domain.repository.ProfileRepository

public object ProfileRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): ProfileRepository = DefaultProfileRepository(
        remoteDataSource = KtorProfileRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

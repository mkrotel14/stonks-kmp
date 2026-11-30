package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.community.data.source.KtorCommunityRemoteDataSource
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository

public object CommunityRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): CommunityRepository = DefaultCommunityRepository(
        remoteDataSource = KtorCommunityRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

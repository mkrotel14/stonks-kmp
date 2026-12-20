package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.community.data.source.KtorCommunityRemoteDataSource
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import io.ktor.client.HttpClient

public object CommunityRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): CommunityRepository =
        create(sessionStore, HttpClientFactory.create())

    internal fun create(sessionStore: SecureSessionStore, client: HttpClient): CommunityRepository = DefaultCommunityRepository(
        remoteDataSource = KtorCommunityRemoteDataSource(client),
        sessionStore = sessionStore,
    )
}

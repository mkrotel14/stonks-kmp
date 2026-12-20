package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.data.source.KtorAuthenticationRemoteDataSource
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import io.ktor.client.HttpClient

public object AuthenticationRepositoryFactory {
    public fun create(
        sessionStore: SecureSessionStore,
        clientName: String,
    ): AuthenticationRepository = create(sessionStore, clientName, HttpClientFactory.create())

    internal fun create(
        sessionStore: SecureSessionStore,
        clientName: String,
        client: HttpClient,
    ): AuthenticationRepository = DefaultAuthenticationRepository(
        remoteDataSource = KtorAuthenticationRemoteDataSource(client, clientName),
        sessionStore = sessionStore,
    )
}

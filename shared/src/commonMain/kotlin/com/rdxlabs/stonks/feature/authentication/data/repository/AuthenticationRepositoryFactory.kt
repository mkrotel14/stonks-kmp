package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.data.source.KtorAuthenticationRemoteDataSource
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

public object AuthenticationRepositoryFactory {
    public fun create(
        sessionStore: SecureSessionStore,
        clientName: String,
    ): AuthenticationRepository = DefaultAuthenticationRepository(
        remoteDataSource = KtorAuthenticationRemoteDataSource(
            client = HttpClientFactory.create(),
            clientName = clientName,
        ),
        sessionStore = sessionStore,
    )
}

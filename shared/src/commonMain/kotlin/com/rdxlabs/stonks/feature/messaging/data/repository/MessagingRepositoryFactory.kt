package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.messaging.data.source.KtorMessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository

public object MessagingRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): MessagingRepository = DefaultMessagingRepository(
        remoteDataSource = KtorMessagingRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

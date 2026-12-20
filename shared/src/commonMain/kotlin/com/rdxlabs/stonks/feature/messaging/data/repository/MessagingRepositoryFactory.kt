package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.messaging.data.source.KtorMessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository
import io.ktor.client.HttpClient

public object MessagingRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): MessagingRepository =
        create(sessionStore, HttpClientFactory.create())

    internal fun create(sessionStore: SecureSessionStore, client: HttpClient): MessagingRepository = DefaultMessagingRepository(
        remoteDataSource = KtorMessagingRemoteDataSource(client),
        sessionStore = sessionStore,
    )
}

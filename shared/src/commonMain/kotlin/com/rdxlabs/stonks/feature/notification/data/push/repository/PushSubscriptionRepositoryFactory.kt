package com.rdxlabs.stonks.feature.notification.data.push.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.notification.data.push.source.KtorPushRemoteDataSource
import com.rdxlabs.stonks.feature.notification.domain.push.repository.PushSubscriptionRepository

public object PushSubscriptionRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): PushSubscriptionRepository =
        DefaultPushSubscriptionRepository(
            remoteDataSource = KtorPushRemoteDataSource(HttpClientFactory.create()),
            sessionStore = sessionStore,
        )
}

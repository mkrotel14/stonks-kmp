package com.rdxlabs.stonks.feature.settings.account.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.settings.account.data.source.KtorAccountSecurityRemoteDataSource
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository

public object AccountSecurityRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): AccountSecurityRepository = DefaultAccountSecurityRepository(
        remoteDataSource = KtorAccountSecurityRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

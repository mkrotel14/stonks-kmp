package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.gateway.data.source.KtorGatewayRemoteDataSource
import com.rdxlabs.stonks.feature.gateway.domain.model.ReconnectPolicy
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json

public object GatewayRepositoryFactory {
    public fun create(
        sessionStore: SecureSessionStore,
        reconnectPolicy: ReconnectPolicy = ReconnectPolicy(),
    ): GatewayRepository {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        return DefaultGatewayRepository(
            remoteDataSource = KtorGatewayRemoteDataSource(HttpClientFactory.create(), json),
            sessionStore = sessionStore,
            reconnectPolicy = reconnectPolicy,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    }
}

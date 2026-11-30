package com.rdxlabs.stonks.feature.deployment.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.deployment.data.source.DeploymentLocalDataSource
import com.rdxlabs.stonks.feature.deployment.data.source.KtorDeploymentRemoteDataSource
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository
import kotlinx.serialization.json.Json

public object DeploymentRepositoryFactory {
    public fun create(
        store: KeyValueStore,
        clientName: String,
        clientVersion: String,
    ): DeploymentRepository {
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
        return DefaultDeploymentRepository(
            remoteDataSource = KtorDeploymentRemoteDataSource(
                client = HttpClientFactory.create(),
                userAgent = "$clientName/$clientVersion",
            ),
            localDataSource = DeploymentLocalDataSource(store, json),
        )
    }
}

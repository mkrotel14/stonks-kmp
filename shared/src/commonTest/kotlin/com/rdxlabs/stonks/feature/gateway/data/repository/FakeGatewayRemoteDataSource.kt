package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.data.source.GatewayConnection
import com.rdxlabs.stonks.feature.gateway.data.source.GatewayRemoteDataSource

internal class FakeGatewayRemoteDataSource(
    results: List<Result<GatewayConnection>>,
) : GatewayRemoteDataSource {
    private val pendingResults = results.toMutableList()
    val tokens = mutableListOf<String>()
    val deployments = mutableListOf<Deployment>()

    override suspend fun connect(deployment: Deployment, token: String): GatewayConnection {
        deployments += deployment
        tokens += token
        return pendingResults.removeFirst().getOrThrow()
    }
}

package com.rdxlabs.stonks.feature.gateway.data.source

import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

internal interface GatewayRemoteDataSource {
    suspend fun connect(deployment: Deployment, token: String): GatewayConnection
}

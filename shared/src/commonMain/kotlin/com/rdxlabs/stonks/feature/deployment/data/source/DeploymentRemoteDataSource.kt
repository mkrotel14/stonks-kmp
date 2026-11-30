package com.rdxlabs.stonks.feature.deployment.data.source

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

internal interface DeploymentRemoteDataSource {
    suspend fun discover(address: String): OperationResult<Deployment>
}

package com.rdxlabs.stonks.feature.gateway.domain.usecase

import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository

public class StartGatewayUseCase(private val repository: GatewayRepository) {
    public suspend operator fun invoke(deployment: Deployment): Unit = repository.start(deployment)
}

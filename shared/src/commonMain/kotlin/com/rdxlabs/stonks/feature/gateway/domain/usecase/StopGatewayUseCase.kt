package com.rdxlabs.stonks.feature.gateway.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository

public class StopGatewayUseCase(private val repository: GatewayRepository) {
    public suspend operator fun invoke(): Unit = repository.stop()
}

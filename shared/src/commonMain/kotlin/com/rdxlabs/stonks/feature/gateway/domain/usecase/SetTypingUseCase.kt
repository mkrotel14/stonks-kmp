package com.rdxlabs.stonks.feature.gateway.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository

public class SetTypingUseCase(private val repository: GatewayRepository) {
    public suspend operator fun invoke(channelId: String, typing: Boolean): Unit =
        repository.setTyping(channelId, typing)
}

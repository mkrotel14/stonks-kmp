package com.rdxlabs.stonks.feature.permission.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine

public class GetChannelPermissionsUseCase(
    private val engine: PermissionEngine,
) {
    public operator fun invoke(
        snapshot: GatewaySnapshot,
        channelId: String,
        userId: String = snapshot.currentUser.id,
    ): PermissionEvaluation = engine.evaluateChannel(snapshot, channelId, userId)
}

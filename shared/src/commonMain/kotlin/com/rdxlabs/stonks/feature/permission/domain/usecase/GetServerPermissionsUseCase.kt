package com.rdxlabs.stonks.feature.permission.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine

public class GetServerPermissionsUseCase(
    private val engine: PermissionEngine,
) {
    public operator fun invoke(
        snapshot: GatewaySnapshot,
        serverId: String,
        userId: String = snapshot.currentUser.id,
    ): PermissionEvaluation = engine.evaluateServer(snapshot, serverId, userId)
}

package com.rdxlabs.stonks.feature.permission.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionDecision
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine

public class CheckServerPermissionsUseCase(
    private val engine: PermissionEngine,
) {
    public operator fun invoke(
        snapshot: GatewaySnapshot,
        serverId: String,
        vararg required: Permission,
        userId: String = snapshot.currentUser.id,
    ): PermissionDecision = engine.evaluateServer(snapshot, serverId, userId).decide(required)
}

private fun PermissionEvaluation.decide(required: Array<out Permission>): PermissionDecision = when (this) {
    is PermissionEvaluation.Available -> if (permissions.allowsAll(*required)) {
        PermissionDecision.Allowed(permissions)
    } else {
        PermissionDecision.Denied(permissions)
    }

    is PermissionEvaluation.Unavailable -> PermissionDecision.Unavailable(reason)
}

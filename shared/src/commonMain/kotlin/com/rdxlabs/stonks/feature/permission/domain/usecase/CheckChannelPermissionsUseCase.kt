package com.rdxlabs.stonks.feature.permission.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionDecision
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine

public class CheckChannelPermissionsUseCase(
    private val engine: PermissionEngine,
) {
    public operator fun invoke(
        snapshot: GatewaySnapshot,
        channelId: String,
        vararg required: Permission,
        userId: String = snapshot.currentUser.id,
    ): PermissionDecision = when (val evaluation = engine.evaluateChannel(snapshot, channelId, userId)) {
        is PermissionEvaluation.Available -> if (evaluation.permissions.allowsAll(*required)) {
            PermissionDecision.Allowed(evaluation.permissions)
        } else {
            PermissionDecision.Denied(evaluation.permissions)
        }

        is PermissionEvaluation.Unavailable -> PermissionDecision.Unavailable(evaluation.reason)
    }
}

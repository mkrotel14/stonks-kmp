package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.service.CommunityAuthorizationPolicy
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.permission.domain.model.Permission

public class UpdateRoleUseCase(
    private val repository: CommunityRepository,
    private val authorization: CommunityAuthorizationPolicy = CommunityAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        serverId: String,
        roleId: String,
        request: RoleUpdateRequest,
    ): OperationResult<Role> {
        authorization.requireRoleAction(snapshot, serverId, roleId, Permission.MANAGE_ROLE)?.let {
            return OperationResult.Failure(it)
        }
        return repository.updateRole(deployment, serverId, roleId, request)
    }
}

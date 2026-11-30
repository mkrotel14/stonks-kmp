package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.CategoryReplacementRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.service.CommunityAuthorizationPolicy
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.permission.domain.model.Permission

public class ReplaceCategoriesUseCase(
    private val repository: CommunityRepository,
    private val authorization: CommunityAuthorizationPolicy = CommunityAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        serverId: String,
        request: CategoryReplacementRequest,
    ): OperationResult<Server> {
        authorization.requireServerPermissions(snapshot, serverId, Permission.MANAGE_CHANNEL)?.let {
            return OperationResult.Failure(it)
        }
        return repository.replaceCategories(deployment, serverId, request)
    }
}

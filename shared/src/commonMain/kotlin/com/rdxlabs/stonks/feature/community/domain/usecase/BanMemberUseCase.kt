package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.service.CommunityAuthorizationPolicy
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.Permission

public class BanMemberUseCase(
    private val repository: CommunityRepository,
    private val authorization: CommunityAuthorizationPolicy = CommunityAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        serverId: String,
        userId: String,
        request: BanMemberRequest,
    ): OperationResult<Unit> {
        authorization.requireMemberAction(
            snapshot,
            serverId,
            userId,
            Permission.BAN_MEMBERS,
            prohibitSelf = true,
        )?.let { return OperationResult.Failure(it) }
        return repository.banMember(deployment, serverId, userId, request)
    }
}

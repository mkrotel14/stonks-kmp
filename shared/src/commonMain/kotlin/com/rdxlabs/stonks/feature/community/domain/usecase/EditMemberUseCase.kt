package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.service.CommunityAuthorizationPolicy
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot

public class EditMemberUseCase(
    private val repository: CommunityRepository,
    private val authorization: CommunityAuthorizationPolicy = CommunityAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        serverId: String,
        userId: String,
        request: MemberEditRequest,
    ): OperationResult<Unit> {
        authorization.requireMemberEdit(snapshot, serverId, userId, request)?.let {
            return OperationResult.Failure(it)
        }
        return repository.editMember(deployment, serverId, userId, request)
    }
}

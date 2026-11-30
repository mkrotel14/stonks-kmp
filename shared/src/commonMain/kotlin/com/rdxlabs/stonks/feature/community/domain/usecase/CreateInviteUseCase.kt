package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.CommunityInvite
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.service.CommunityAuthorizationPolicy
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.Permission

public class CreateInviteUseCase(
    private val repository: CommunityRepository,
    private val authorization: CommunityAuthorizationPolicy = CommunityAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        channelId: String,
        request: CreateInviteRequest,
    ): OperationResult<CommunityInvite> {
        authorization.requireChannelPermissions(snapshot, channelId, Permission.INVITE_OTHERS)?.let {
            return OperationResult.Failure(it)
        }
        return repository.createInvite(deployment, channelId, request)
    }
}

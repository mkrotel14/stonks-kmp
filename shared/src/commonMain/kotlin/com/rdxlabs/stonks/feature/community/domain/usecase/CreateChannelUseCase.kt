package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.service.CommunityAuthorizationPolicy
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.permission.domain.model.Permission

public class CreateChannelUseCase(
    private val repository: CommunityRepository,
    private val authorization: CommunityAuthorizationPolicy = CommunityAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        serverId: String,
        request: ChannelCreateRequest,
    ): OperationResult<Channel> {
        authorization.requireServerPermissions(snapshot, serverId, Permission.MANAGE_CHANNEL)?.let {
            return OperationResult.Failure(it)
        }
        return repository.createChannel(deployment, serverId, request)
    }
}

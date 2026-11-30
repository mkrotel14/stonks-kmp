package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.InviteJoinResult
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class JoinInviteUseCase(
    private val repository: CommunityRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        code: String,
    ): OperationResult<InviteJoinResult> = repository.joinInvite(deployment, code)
}

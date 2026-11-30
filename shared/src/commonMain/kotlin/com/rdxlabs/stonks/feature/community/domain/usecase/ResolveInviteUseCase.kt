package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.ResolvedInvite
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class ResolveInviteUseCase(
    private val repository: CommunityRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        code: String,
    ): OperationResult<ResolvedInvite> = repository.resolveInvite(deployment, code)
}

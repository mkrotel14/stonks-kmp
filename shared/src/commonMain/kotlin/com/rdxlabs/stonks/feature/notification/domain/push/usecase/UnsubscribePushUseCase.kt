package com.rdxlabs.stonks.feature.notification.domain.push.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.notification.domain.push.repository.PushSubscriptionRepository

public class UnsubscribePushUseCase(
    private val repository: PushSubscriptionRepository,
) {
    public suspend operator fun invoke(deployment: Deployment): OperationResult<Unit> =
        repository.unsubscribe(deployment)
}

package com.rdxlabs.stonks.feature.notification.domain.push.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.notification.domain.push.model.PushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.repository.PushSubscriptionRepository
import com.rdxlabs.stonks.feature.notification.domain.push.validation.PushSubscriptionValidator

public class SubscribePushUseCase(
    private val repository: PushSubscriptionRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        subscription: PushSubscription,
    ): OperationResult<Unit> {
        val issues = PushSubscriptionValidator.validate(subscription)
        return if (issues.isEmpty()) repository.subscribe(deployment, subscription)
        else PushSubscriptionUseCaseValidation.failure(issues)
    }
}

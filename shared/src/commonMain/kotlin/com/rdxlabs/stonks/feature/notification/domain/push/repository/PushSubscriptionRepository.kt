package com.rdxlabs.stonks.feature.notification.domain.push.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.notification.domain.push.model.PushSubscription

public interface PushSubscriptionRepository {
    public suspend fun subscribe(
        deployment: Deployment,
        subscription: PushSubscription,
    ): OperationResult<Unit>

    public suspend fun unsubscribe(deployment: Deployment): OperationResult<Unit>
}

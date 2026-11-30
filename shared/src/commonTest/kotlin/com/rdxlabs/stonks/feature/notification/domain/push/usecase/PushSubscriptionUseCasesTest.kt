package com.rdxlabs.stonks.feature.notification.domain.push.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.notification.domain.push.model.ApnsPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.PushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.repository.PushSubscriptionRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PushSubscriptionUseCasesTest {
    @Test
    fun subscribeValidatesBeforeRoutingToRepository() = runTest {
        val repository = FakePushRepository()
        val invalid = SubscribePushUseCase(repository)(deployment(), ApnsPushSubscription(" "))

        assertIs<OperationResult.Failure>(invalid)
        assertNull(repository.subscription)

        val valid = ApnsPushSubscription("device-token")
        assertIs<OperationResult.Success<Unit>>(SubscribePushUseCase(repository)(deployment(), valid))
        assertEquals(valid, repository.subscription)
    }

    @Test
    fun unsubscribeRoutesToRepository() = runTest {
        val repository = FakePushRepository()

        assertIs<OperationResult.Success<Unit>>(UnsubscribePushUseCase(repository)(deployment()))
        assertEquals(1, repository.unsubscribeCalls)
    }
}

private class FakePushRepository : PushSubscriptionRepository {
    var subscription: PushSubscription? = null
    var unsubscribeCalls: Int = 0

    override suspend fun subscribe(
        deployment: Deployment,
        subscription: PushSubscription,
    ): OperationResult<Unit> {
        this.subscription = subscription
        return OperationResult.Success(Unit)
    }

    override suspend fun unsubscribe(deployment: Deployment): OperationResult<Unit> {
        unsubscribeCalls++
        return OperationResult.Success(Unit)
    }
}

private fun deployment(): Deployment = Deployment(
    "https://chat.example",
    "Chat",
    false,
    "0.8",
    DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1_000_000),
    DeploymentEndpoints("https://chat.example/api", "wss://chat.example", null, null, null, false),
)

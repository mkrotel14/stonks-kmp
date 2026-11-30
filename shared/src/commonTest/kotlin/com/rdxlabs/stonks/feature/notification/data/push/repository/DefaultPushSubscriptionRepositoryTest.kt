package com.rdxlabs.stonks.feature.notification.data.push.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.notification.data.push.dto.PushSubscriptionDto
import com.rdxlabs.stonks.feature.notification.data.push.model.PushRemoteException
import com.rdxlabs.stonks.feature.notification.data.push.model.PushSessionRejection
import com.rdxlabs.stonks.feature.notification.data.push.source.PushRemoteDataSource
import com.rdxlabs.stonks.feature.notification.domain.push.model.ApnsPushSubscription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DefaultPushSubscriptionRepositoryTest {
    @Test
    fun subscribeUsesDeploymentKeyedSessionAndMapsSubscription() = runTest {
        val remote = FakePushRemote()
        val store = FakePushSessionStore()
        val result = DefaultPushSubscriptionRepository(remote, store)
            .subscribe(deployment(), ApnsPushSubscription("device-token"))

        assertIs<OperationResult.Success<Unit>>(result)
        assertEquals(listOf(API_URL), store.readKeys)
        assertEquals(API_URL, remote.apiUrl)
        assertEquals("session-token", remote.sessionToken)
        assertEquals(PushSubscriptionDto("apn", "", "device-token"), remote.subscription)
    }

    @Test
    fun unsubscribeUsesDeploymentKeyedSession() = runTest {
        val remote = FakePushRemote()
        val store = FakePushSessionStore()

        assertIs<OperationResult.Success<Unit>>(
            DefaultPushSubscriptionRepository(remote, store).unsubscribe(deployment()),
        )
        assertEquals(1, remote.unsubscribeCalls)
        assertEquals(listOf(API_URL), store.readKeys)
    }

    @Test
    fun definitiveUnauthorizedRemovesSessionButForbiddenPreservesIt() = runTest {
        val invalidStore = FakePushSessionStore()
        val invalidRemote = FakePushRemote().apply {
            failure = PushRemoteException(
                AppError(AppErrorCode.UNAUTHORIZED, "invalid", false),
                PushSessionRejection.INVALID_SESSION,
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultPushSubscriptionRepository(invalidRemote, invalidStore).unsubscribe(deployment())),
        )
        assertEquals(listOf(API_URL), invalidStore.removeKeys)

        val deniedStore = FakePushSessionStore()
        val deniedRemote = FakePushRemote().apply {
            failure = PushRemoteException(
                AppError(AppErrorCode.UNAUTHORIZED, "denied", false),
                PushSessionRejection.PERMISSION_DENIED,
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultPushSubscriptionRepository(deniedRemote, deniedStore).unsubscribe(deployment())),
        )
        assertEquals(emptyList(), deniedStore.removeKeys)
        assertEquals(SessionCredential("session-token", "session-id"), deniedStore.credential)
    }

    @Test
    fun missingAndFailingSecureStorageReturnTypedFailures() = runTest {
        val missingStore = FakePushSessionStore().apply { credential = null }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultPushSubscriptionRepository(FakePushRemote(), missingStore).unsubscribe(deployment())),
        )

        val readFailure = FakePushSessionStore().apply { readFailure = IllegalStateException("secure details") }
        assertEquals(
            AppErrorCode.STORAGE_FAILURE,
            failure(DefaultPushSubscriptionRepository(FakePushRemote(), readFailure).unsubscribe(deployment())),
        )

        val removeFailure = FakePushSessionStore().apply { removeFailure = IllegalStateException("secure details") }
        val remote = FakePushRemote().apply {
            failure = PushRemoteException(
                AppError(AppErrorCode.UNAUTHORIZED, "invalid", false),
                PushSessionRejection.INVALID_SESSION,
            )
        }
        assertEquals(
            AppErrorCode.STORAGE_FAILURE,
            failure(DefaultPushSubscriptionRepository(remote, removeFailure).unsubscribe(deployment())),
        )
    }

    @Test
    fun cancellationFromRemoteAndSecureStoragePropagates() = runTest {
        val remote = FakePushRemote().apply { failure = CancellationException("remote cancelled") }
        assertFailsWith<CancellationException> {
            DefaultPushSubscriptionRepository(remote, FakePushSessionStore()).unsubscribe(deployment())
        }

        val store = FakePushSessionStore().apply { readFailure = CancellationException("storage cancelled") }
        assertFailsWith<CancellationException> {
            DefaultPushSubscriptionRepository(FakePushRemote(), store).unsubscribe(deployment())
        }

        val cleanupStore = FakePushSessionStore().apply {
            removeFailure = CancellationException("cleanup cancelled")
        }
        val invalidSessionRemote = FakePushRemote().apply {
            failure = PushRemoteException(
                AppError(AppErrorCode.UNAUTHORIZED, "invalid", false),
                PushSessionRejection.INVALID_SESSION,
            )
        }
        assertFailsWith<CancellationException> {
            DefaultPushSubscriptionRepository(invalidSessionRemote, cleanupStore).unsubscribe(deployment())
        }
    }

    private fun failure(result: OperationResult<*>): AppErrorCode =
        assertIs<OperationResult.Failure>(result).error.code

    private companion object {
        const val API_URL: String = "https://chat.example/api"
    }
}

private class FakePushRemote : PushRemoteDataSource {
    var apiUrl: String? = null
    var sessionToken: String? = null
    var subscription: PushSubscriptionDto? = null
    var unsubscribeCalls: Int = 0
    var failure: Throwable? = null

    override suspend fun subscribe(
        apiUrl: String,
        sessionToken: String,
        subscription: PushSubscriptionDto,
    ) {
        failure?.let { throw it }
        this.apiUrl = apiUrl
        this.sessionToken = sessionToken
        this.subscription = subscription
    }

    override suspend fun unsubscribe(apiUrl: String, sessionToken: String) {
        failure?.let { throw it }
        this.apiUrl = apiUrl
        this.sessionToken = sessionToken
        unsubscribeCalls++
    }
}

private class FakePushSessionStore : SecureSessionStore {
    var credential: SessionCredential? = SessionCredential("session-token", "session-id")
    val readKeys: MutableList<String> = mutableListOf()
    val removeKeys: MutableList<String> = mutableListOf()
    var readFailure: Throwable? = null
    var removeFailure: Throwable? = null

    override suspend fun read(deploymentKey: String): SessionCredential? {
        readFailure?.let { throw it }
        readKeys += deploymentKey
        return credential
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        this.credential = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removeFailure?.let { throw it }
        removeKeys += deploymentKey
        credential = null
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

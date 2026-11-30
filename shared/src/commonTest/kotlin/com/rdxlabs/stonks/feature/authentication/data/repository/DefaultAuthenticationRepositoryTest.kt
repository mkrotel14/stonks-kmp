package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticatedUser
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaChallenge
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class DefaultAuthenticationRepositoryTest {
    private val deployment = AuthenticationFixtures.deployment()
    private val user = AuthenticatedUser("user-id", "Stonks User")

    @Test
    fun storesSuccessfulCredentialsByDeploymentWithoutReturningTheToken() = runTest {
        val credential = SessionCredential("secret-token", "session-id")
        val store = FakeSecureSessionStore()
        val remote = FakeAuthenticationRemoteDataSource(
            loginResult = RemoteLoginResult.Success(credential),
            resolvedSession = AuthenticationSession.Authenticated(user),
        )
        val repository = DefaultAuthenticationRepository(remote, store)

        val result = repository.login(deployment, EmailPasswordLogin("user@example.com", "password"))

        assertEquals(user, assertIs<OperationResult.Success<LoginOutcome>>(result).value.let {
            assertIs<LoginOutcome.Authenticated>(it).user
        })
        assertEquals(credential, store.read(deployment.endpoints.api))
    }

    @Test
    fun returnsMfaWithoutWritingSessionCredentials() = runTest {
        val store = FakeSecureSessionStore()
        val challenge = MfaChallenge("ticket", listOf(MfaMethod.TOTP))
        val repository = DefaultAuthenticationRepository(
            FakeAuthenticationRemoteDataSource(
                loginResult = RemoteLoginResult.MfaRequired(challenge),
                resolvedSession = AuthenticationSession.Onboarding,
            ),
            store,
        )

        val result = repository.login(deployment, EmailPasswordLogin("user@example.com", "password"))

        assertEquals(
            challenge, assertIs<LoginOutcome.MfaRequired>(
                assertIs<OperationResult.Success<LoginOutcome>>(result).value,
            ).challenge
        )
        assertNull(store.read(deployment.endpoints.api))
    }

    @Test
    fun removesRejectedPersistedCredentials() = runTest {
        val store = FakeSecureSessionStore()
        store.write(deployment.endpoints.api, SessionCredential("expired", "session-id"))
        val remote = FakeAuthenticationRemoteDataSource(
            loginResult = RemoteLoginResult.Disabled,
            resolvedSession = AuthenticationSession.Onboarding,
        ).apply {
            resolveFailure = DataException(
                AppError(AppErrorCode.UNAUTHORIZED, "Expired", retryable = false),
            )
        }
        val repository = DefaultAuthenticationRepository(remote, store)

        val result = repository.restoreSession(deployment)

        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(result).error.code)
        assertNull(store.read(deployment.endpoints.api))
    }

    @Test
    fun repositoryDoesNotConvertCancellationIntoAStorageFailure() = runTest {
        val cancellingStore = object : SecureSessionStore {
            override suspend fun read(deploymentKey: String): SessionCredential? =
                throw CancellationException("cancelled")

            override suspend fun write(deploymentKey: String, credential: SessionCredential) = Unit

            override suspend fun remove(deploymentKey: String) = Unit
        }
        val repository = DefaultAuthenticationRepository(
            FakeAuthenticationRemoteDataSource(RemoteLoginResult.Disabled, AuthenticationSession.Onboarding),
            cancellingStore,
        )

        assertFailsWith<CancellationException> { repository.restoreSession(deployment) }
    }

    @Test
    fun isolatesCredentialsBetweenDeployments() = runTest {
        val first = AuthenticationFixtures.deployment("https://first.example/api")
        val second = AuthenticationFixtures.deployment("https://second.example/api")
        val store = FakeSecureSessionStore()
        store.write(first.endpoints.api, SessionCredential("first-token", "first-session"))
        val repository = DefaultAuthenticationRepository(
            FakeAuthenticationRemoteDataSource(
                loginResult = RemoteLoginResult.Disabled,
                resolvedSession = AuthenticationSession.Authenticated(user),
            ),
            store,
        )

        val result = repository.restoreSession(second)

        assertNull(assertIs<OperationResult.Success<AuthenticationSession?>>(result).value)
    }
}

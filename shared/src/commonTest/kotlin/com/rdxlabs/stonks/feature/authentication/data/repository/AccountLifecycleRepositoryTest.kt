package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AccountLifecycleRepositoryTest {
    private val deployment = AuthenticationFixtures.deployment()

    @Test
    fun delegatesEveryAccountWorkflowWithoutTouchingSessionStorage() = runTest {
        val remote = FakeAuthenticationRemoteDataSource(
            RemoteLoginResult.Disabled,
            AuthenticationSession.Onboarding,
        )
        val store = FakeSecureSessionStore()
        val repository = DefaultAuthenticationRepository(remote, store)
        val registration = AccountRegistration("user@example.com", "password", "invite", "captcha")
        val emailRequest = AccountEmailRequest("user@example.com", "captcha")
        val confirmation = PasswordResetConfirmation("token", "password", removeSessions = true)

        assertIs<OperationResult.Success<Unit>>(repository.signUp(deployment, registration))
        assertEquals(registration, remote.registration)
        assertIs<OperationResult.Success<Unit>>(repository.resendVerification(deployment, emailRequest))
        assertEquals(emailRequest, remote.emailRequest)
        assertIs<OperationResult.Success<Unit>>(repository.verifyEmail(deployment, "code"))
        assertEquals("code", remote.verificationCode)
        assertIs<OperationResult.Success<Unit>>(repository.requestPasswordReset(deployment, emailRequest))
        assertEquals(emailRequest, remote.emailRequest)
        assertIs<OperationResult.Success<Unit>>(repository.confirmPasswordReset(deployment, confirmation))
        assertEquals(confirmation, remote.resetConfirmation)
        assertEquals(null, store.read(deployment.endpoints.api))
    }
}

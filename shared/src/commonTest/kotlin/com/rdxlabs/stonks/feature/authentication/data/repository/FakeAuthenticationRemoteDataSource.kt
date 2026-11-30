package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.data.source.AuthenticationRemoteDataSource
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation

internal class FakeAuthenticationRemoteDataSource(
    var loginResult: RemoteLoginResult,
    var resolvedSession: AuthenticationSession,
) : AuthenticationRemoteDataSource {
    var resolveFailure: DataException? = null
    var logoutCalled: Boolean = false
    var registration: AccountRegistration? = null
    var emailRequest: AccountEmailRequest? = null
    var verificationCode: String? = null
    var resetConfirmation: PasswordResetConfirmation? = null

    override suspend fun signUp(apiUrl: String, registration: AccountRegistration) {
        this.registration = registration
    }

    override suspend fun resendVerification(apiUrl: String, request: AccountEmailRequest) {
        emailRequest = request
    }

    override suspend fun verifyEmail(apiUrl: String, code: String) {
        verificationCode = code
    }

    override suspend fun requestPasswordReset(apiUrl: String, request: AccountEmailRequest) {
        emailRequest = request
    }

    override suspend fun confirmPasswordReset(apiUrl: String, confirmation: PasswordResetConfirmation) {
        resetConfirmation = confirmation
    }

    override suspend fun login(apiUrl: String, credentials: EmailPasswordLogin): RemoteLoginResult = loginResult

    override suspend fun completeMfa(apiUrl: String, submission: MfaSubmission): RemoteLoginResult = loginResult

    override suspend fun resolveSession(apiUrl: String, token: String): AuthenticationSession {
        resolveFailure?.let { throw it }
        return resolvedSession
    }

    override suspend fun completeOnboarding(
        apiUrl: String,
        token: String,
        username: String,
    ): AuthenticationSession.Authenticated = resolvedSession as AuthenticationSession.Authenticated

    override suspend fun logout(apiUrl: String, token: String) {
        logoutCalled = true
    }
}

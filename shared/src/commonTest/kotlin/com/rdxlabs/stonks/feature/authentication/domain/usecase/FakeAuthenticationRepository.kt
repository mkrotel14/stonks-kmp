package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

internal class FakeAuthenticationRepository : AuthenticationRepository {
    var receivedRegistration: AccountRegistration? = null
    var receivedEmailRequest: AccountEmailRequest? = null
    var receivedVerificationCode: String? = null
    var receivedResetConfirmation: PasswordResetConfirmation? = null
    var receivedCredentials: EmailPasswordLogin? = null
    var receivedMfa: MfaSubmission? = null
    var receivedUsername: String? = null
    var loginResult: OperationResult<LoginOutcome> = OperationResult.Success(LoginOutcome.Onboarding)

    override suspend fun signUp(
        deployment: Deployment,
        registration: AccountRegistration,
    ): OperationResult<Unit> {
        receivedRegistration = registration
        return OperationResult.Success(Unit)
    }

    override suspend fun resendVerification(
        deployment: Deployment,
        request: AccountEmailRequest,
    ): OperationResult<Unit> {
        receivedEmailRequest = request
        return OperationResult.Success(Unit)
    }

    override suspend fun verifyEmail(deployment: Deployment, code: String): OperationResult<Unit> {
        receivedVerificationCode = code
        return OperationResult.Success(Unit)
    }

    override suspend fun requestPasswordReset(
        deployment: Deployment,
        request: AccountEmailRequest,
    ): OperationResult<Unit> {
        receivedEmailRequest = request
        return OperationResult.Success(Unit)
    }

    override suspend fun confirmPasswordReset(
        deployment: Deployment,
        confirmation: PasswordResetConfirmation,
    ): OperationResult<Unit> {
        receivedResetConfirmation = confirmation
        return OperationResult.Success(Unit)
    }

    override suspend fun login(
        deployment: Deployment,
        credentials: EmailPasswordLogin,
    ): OperationResult<LoginOutcome> {
        receivedCredentials = credentials
        return loginResult
    }

    override suspend fun completeMfa(
        deployment: Deployment,
        submission: MfaSubmission,
    ): OperationResult<LoginOutcome> {
        receivedMfa = submission
        return loginResult
    }

    override suspend fun restoreSession(deployment: Deployment): OperationResult<AuthenticationSession?> =
        OperationResult.Success(null)

    override suspend fun completeOnboarding(
        deployment: Deployment,
        username: String,
    ): OperationResult<AuthenticationSession.Authenticated> {
        receivedUsername = username
        error("Not required by validation tests")
    }

    override suspend fun logout(deployment: Deployment): OperationResult<Unit> = OperationResult.Success(Unit)
}

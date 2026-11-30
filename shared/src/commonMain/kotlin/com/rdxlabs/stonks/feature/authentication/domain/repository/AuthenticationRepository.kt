package com.rdxlabs.stonks.feature.authentication.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public interface AuthenticationRepository {
    public suspend fun signUp(
        deployment: Deployment,
        registration: AccountRegistration,
    ): OperationResult<Unit>

    public suspend fun resendVerification(
        deployment: Deployment,
        request: AccountEmailRequest,
    ): OperationResult<Unit>

    public suspend fun verifyEmail(deployment: Deployment, code: String): OperationResult<Unit>

    public suspend fun requestPasswordReset(
        deployment: Deployment,
        request: AccountEmailRequest,
    ): OperationResult<Unit>

    public suspend fun confirmPasswordReset(
        deployment: Deployment,
        confirmation: PasswordResetConfirmation,
    ): OperationResult<Unit>

    public suspend fun login(
        deployment: Deployment,
        credentials: EmailPasswordLogin,
    ): OperationResult<LoginOutcome>

    public suspend fun completeMfa(
        deployment: Deployment,
        submission: MfaSubmission,
    ): OperationResult<LoginOutcome>

    public suspend fun restoreSession(deployment: Deployment): OperationResult<AuthenticationSession?>

    public suspend fun completeOnboarding(
        deployment: Deployment,
        username: String,
    ): OperationResult<AuthenticationSession.Authenticated>

    public suspend fun logout(deployment: Deployment): OperationResult<Unit>
}

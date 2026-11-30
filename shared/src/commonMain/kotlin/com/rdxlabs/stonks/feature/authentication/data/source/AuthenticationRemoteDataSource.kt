package com.rdxlabs.stonks.feature.authentication.data.source

import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation

internal interface AuthenticationRemoteDataSource {
    suspend fun signUp(apiUrl: String, registration: AccountRegistration)

    suspend fun resendVerification(apiUrl: String, request: AccountEmailRequest)

    suspend fun verifyEmail(apiUrl: String, code: String)

    suspend fun requestPasswordReset(apiUrl: String, request: AccountEmailRequest)

    suspend fun confirmPasswordReset(apiUrl: String, confirmation: PasswordResetConfirmation)

    suspend fun login(apiUrl: String, credentials: EmailPasswordLogin): RemoteLoginResult

    suspend fun completeMfa(apiUrl: String, submission: MfaSubmission): RemoteLoginResult

    suspend fun resolveSession(apiUrl: String, token: String): AuthenticationSession

    suspend fun completeOnboarding(
        apiUrl: String,
        token: String,
        username: String,
    ): AuthenticationSession.Authenticated

    suspend fun logout(apiUrl: String, token: String)
}

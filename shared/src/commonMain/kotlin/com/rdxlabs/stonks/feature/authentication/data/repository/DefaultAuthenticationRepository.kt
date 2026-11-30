package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.data.source.AuthenticationRemoteDataSource
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import kotlinx.coroutines.CancellationException

internal class DefaultAuthenticationRepository(
    private val remoteDataSource: AuthenticationRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : AuthenticationRepository {
    override suspend fun signUp(
        deployment: Deployment,
        registration: AccountRegistration,
    ): OperationResult<Unit> = operation {
        remoteDataSource.signUp(deployment.endpoints.api, registration)
    }

    override suspend fun resendVerification(
        deployment: Deployment,
        request: AccountEmailRequest,
    ): OperationResult<Unit> = operation {
        remoteDataSource.resendVerification(deployment.endpoints.api, request)
    }

    override suspend fun verifyEmail(deployment: Deployment, code: String): OperationResult<Unit> = operation {
        remoteDataSource.verifyEmail(deployment.endpoints.api, code)
    }

    override suspend fun requestPasswordReset(
        deployment: Deployment,
        request: AccountEmailRequest,
    ): OperationResult<Unit> = operation {
        remoteDataSource.requestPasswordReset(deployment.endpoints.api, request)
    }

    override suspend fun confirmPasswordReset(
        deployment: Deployment,
        confirmation: PasswordResetConfirmation,
    ): OperationResult<Unit> = operation {
        remoteDataSource.confirmPasswordReset(deployment.endpoints.api, confirmation)
    }

    override suspend fun login(
        deployment: Deployment,
        credentials: EmailPasswordLogin,
    ): OperationResult<LoginOutcome> = operation {
        completeLogin(deployment, remoteDataSource.login(deployment.endpoints.api, credentials))
    }

    override suspend fun completeMfa(
        deployment: Deployment,
        submission: MfaSubmission,
    ): OperationResult<LoginOutcome> = operation {
        completeLogin(deployment, remoteDataSource.completeMfa(deployment.endpoints.api, submission))
    }

    override suspend fun restoreSession(deployment: Deployment): OperationResult<AuthenticationSession?> = operation {
        val credential = sessionStore.read(deployment.key) ?: return@operation null
        try {
            remoteDataSource.resolveSession(deployment.endpoints.api, credential.token)
        } catch (error: DataException) {
            if (error.error.code == AppErrorCode.UNAUTHORIZED) sessionStore.remove(deployment.key)
            throw error
        }
    }

    override suspend fun completeOnboarding(
        deployment: Deployment,
        username: String,
    ): OperationResult<AuthenticationSession.Authenticated> = operation {
        val credential = sessionStore.read(deployment.key) ?: throw DataException(expiredSession())
        remoteDataSource.completeOnboarding(deployment.endpoints.api, credential.token, username)
    }

    override suspend fun logout(deployment: Deployment): OperationResult<Unit> = operation {
        val credential = sessionStore.read(deployment.key)
        sessionStore.remove(deployment.key)
        if (credential != null) {
            try {
                remoteDataSource.logout(deployment.endpoints.api, credential.token)
            } catch (error: CancellationException) {
                throw error
            } catch (_: DataException) {
                // Local logout succeeds even when the remote session is already unavailable.
            }
        }
    }

    private suspend fun completeLogin(
        deployment: Deployment,
        result: RemoteLoginResult,
    ): LoginOutcome = when (result) {
        RemoteLoginResult.Disabled -> throw DataException(
            AppError(AppErrorCode.UNAUTHORIZED, "This account is disabled.", retryable = false),
        )

        is RemoteLoginResult.MfaRequired -> LoginOutcome.MfaRequired(result.challenge)
        is RemoteLoginResult.Success -> establishSession(deployment, result.credential)
    }

    private suspend fun establishSession(
        deployment: Deployment,
        credential: SessionCredential,
    ): LoginOutcome {
        sessionStore.write(deployment.key, credential)
        return when (val session = remoteDataSource.resolveSession(deployment.endpoints.api, credential.token)) {
            is AuthenticationSession.Authenticated -> LoginOutcome.Authenticated(session.user)
            AuthenticationSession.Onboarding -> LoginOutcome.Onboarding
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                AppErrorCode.STORAGE_FAILURE,
                "Could not access secure session storage.",
                retryable = true,
            ),
        )
    }

    private fun expiredSession(): AppError = AppError(
        AppErrorCode.UNAUTHORIZED,
        "Your session expired. Log in again.",
        retryable = false,
    )
}

private val Deployment.key: String
    get() = endpoints.api

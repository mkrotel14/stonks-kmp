package com.rdxlabs.stonks.feature.settings.account.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.data.mapper.AccountSecurityRequestMapper
import com.rdxlabs.stonks.feature.settings.account.data.mapper.AccountSecurityResponseMapper
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRejection
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRemoteException
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityStorageException
import com.rdxlabs.stonks.feature.settings.account.data.source.AccountSecurityRemoteDataSource
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountInfo
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountMfaMethod
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaStatus
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import com.rdxlabs.stonks.feature.settings.account.domain.model.RecoveryCodes
import com.rdxlabs.stonks.feature.settings.account.domain.model.TotpSecret
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.CancellationException

internal class DefaultAccountSecurityRepository(
    private val remoteDataSource: AccountSecurityRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : AccountSecurityRepository {
    override suspend fun getAccountInfo(deployment: Deployment): OperationResult<AccountInfo> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.account(remoteDataSource.getAccountInfo(api, token))
        }
    }

    override suspend fun getMfaStatus(deployment: Deployment): OperationResult<MfaStatus> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.status(remoteDataSource.getMfaStatus(api, token))
        }
    }

    override suspend fun getMfaMethods(deployment: Deployment): OperationResult<List<AccountMfaMethod>> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.methods(remoteDataSource.getMfaMethods(api, token))
        }
    }

    override suspend fun acquireMfaTicket(
        deployment: Deployment,
        verification: MfaVerification,
    ): OperationResult<MfaTicket> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.ticket(
                remoteDataSource.acquireMfaTicket(api, token, AccountSecurityRequestMapper.mfa(verification)),
            )
        }
    }

    override suspend fun viewRecoveryCodes(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<RecoveryCodes> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.recoveryCodes(
                remoteDataSource.viewRecoveryCodes(api, token, ticket.token),
            )
        }
    }

    override suspend fun regenerateRecoveryCodes(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<RecoveryCodes> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.recoveryCodes(
                remoteDataSource.regenerateRecoveryCodes(api, token, ticket.token),
            )
        }
    }

    override suspend fun generateTotpSecret(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<TotpSecret> = operation {
        authenticated(deployment) { api, token ->
            AccountSecurityResponseMapper.totpSecret(
                remoteDataSource.generateTotpSecret(api, token, ticket.token),
            )
        }
    }

    override suspend fun enableTotp(deployment: Deployment, code: String): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token ->
            remoteDataSource.enableTotp(api, token, AccountSecurityRequestMapper.totp(code))
        }
    }

    override suspend fun disableTotp(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token -> remoteDataSource.disableTotp(api, token, ticket.token) }
    }

    override suspend fun changeUsername(
        deployment: Deployment,
        request: ChangeUsernameRequest,
    ): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token ->
            remoteDataSource.changeUsername(api, token, AccountSecurityRequestMapper.username(request))
        }
    }

    override suspend fun changeEmail(
        deployment: Deployment,
        request: ChangeEmailRequest,
        ticket: MfaTicket?,
    ): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token ->
            remoteDataSource.changeEmail(api, token, AccountSecurityRequestMapper.email(request), ticket?.token)
        }
    }

    override suspend fun changePassword(
        deployment: Deployment,
        request: ChangePasswordRequest,
        ticket: MfaTicket?,
    ): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token ->
            remoteDataSource.changePassword(api, token, AccountSecurityRequestMapper.password(request), ticket?.token)
        }
    }

    override suspend fun disableAccount(deployment: Deployment, ticket: MfaTicket): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token -> remoteDataSource.disableAccount(api, token, ticket.token) }
        removeSession(deployment)
    }

    override suspend fun requestAccountDeletion(
        deployment: Deployment,
        ticket: MfaTicket,
    ): OperationResult<Unit> = operation {
        authenticated(deployment) { api, token ->
            remoteDataSource.requestAccountDeletion(api, token, ticket.token)
        }
    }

    override suspend fun confirmAccountDeletion(
        deployment: Deployment,
        request: ConfirmAccountDeletionRequest,
    ): OperationResult<Unit> = operation {
        remoteDataSource.confirmAccountDeletion(
            deployment.endpoints.api,
            AccountSecurityRequestMapper.deletionConfirmation(request),
        )
    }

    private suspend fun <T> authenticated(
        deployment: Deployment,
        block: suspend (apiUrl: String, sessionToken: String) -> T,
    ): T {
        val credential = try {
            sessionStore.read(deployment.key)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw AccountSecurityStorageException()
        } ?: throw AccountSecurityRemoteException(expiredSession(), AccountSecurityRejection.SESSION)

        return try {
            block(deployment.endpoints.api, credential.token)
        } catch (error: AccountSecurityRemoteException) {
            if (error.rejection == AccountSecurityRejection.SESSION) removeSession(deployment)
            throw error
        }
    }

    private suspend fun removeSession(deployment: Deployment) {
        try {
            sessionStore.remove(deployment.key)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw AccountSecurityStorageException()
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: AccountSecurityRemoteException) {
        OperationResult.Failure(error.error)
    } catch (_: AccountSecurityStorageException) {
        OperationResult.Failure(storageFailure())
    } catch (_: IllegalArgumentException) {
        OperationResult.Failure(invalidResponse())
    } catch (_: IllegalStateException) {
        OperationResult.Failure(invalidResponse())
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(AppErrorCode.UNKNOWN, "The account security operation could not be completed.", retryable = false),
        )
    }

    private fun expiredSession(): AppError = AppError(
        AppErrorCode.UNAUTHORIZED,
        "Your session expired. Log in again.",
        retryable = false,
    )

    private fun storageFailure(): AppError = AppError(
        AppErrorCode.STORAGE_FAILURE,
        "Could not access secure session storage.",
        retryable = true,
    )

    private fun invalidResponse(): AppError = AppError(
        AppErrorCode.SERVER_FAILURE,
        "The server returned an invalid account security response.",
        retryable = false,
    )
}

private val Deployment.key: String
    get() = endpoints.api

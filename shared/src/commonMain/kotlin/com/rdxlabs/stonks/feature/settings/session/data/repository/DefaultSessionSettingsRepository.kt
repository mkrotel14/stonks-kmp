package com.rdxlabs.stonks.feature.settings.session.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.session.data.mapper.SessionSettingsMapper
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejectionException
import com.rdxlabs.stonks.feature.settings.session.data.source.SessionSettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession
import com.rdxlabs.stonks.feature.settings.session.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository
import kotlinx.coroutines.CancellationException

internal class DefaultSessionSettingsRepository(
    private val remoteDataSource: SessionSettingsRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : SessionSettingsRepository {
    override suspend fun list(deployment: Deployment): OperationResult<List<AccountSession>> = operation {
        authenticated(deployment) { credential ->
            remoteDataSource.list(deployment.endpoints.api, credential.token)
                .map { SessionSettingsMapper.session(it, credential.sessionId) }
        }
    }

    override suspend fun rename(
        deployment: Deployment,
        sessionId: String,
        name: String,
    ): OperationResult<AccountSession> = operation {
        requireNonBlank(sessionId, "sessionId")
        authenticated(deployment) { credential ->
            val dto = remoteDataSource.rename(
                deployment.endpoints.api,
                credential.token,
                sessionId,
                SessionSettingsMapper.editRequest(name),
            )
            val renamed = SessionSettingsMapper.session(dto, credential.sessionId)
            if (renamed.id != sessionId) invalidResponse()
            renamed
        }
    }

    override suspend fun revoke(
        deployment: Deployment,
        sessionId: String,
        ticket: MfaTicket,
    ): OperationResult<Unit> = operation {
        requireNonBlank(sessionId, "sessionId")
        requireNonBlank(ticket.value, "ticket")
        authenticated(deployment) { credential ->
            if (credential.sessionId == sessionId) {
                throw DataException(
                    AppError(
                        AppErrorCode.INVALID_INPUT,
                        "The current session cannot be revoked individually; use revoke all with revokeSelf.",
                        false,
                    ),
                )
            }
            remoteDataSource.revoke(deployment.endpoints.api, credential.token, sessionId, ticket.value)
        }
    }

    override suspend fun revokeAll(
        deployment: Deployment,
        revokeSelf: Boolean,
        ticket: MfaTicket,
    ): OperationResult<Unit> = operation {
        requireNonBlank(ticket.value, "ticket")
        authenticated(deployment) { credential ->
            remoteDataSource.revokeAll(deployment.endpoints.api, credential.token, revokeSelf, ticket.value)
            if (revokeSelf) removeCredential(deployment)
        }
    }

    private suspend fun <T> authenticated(
        deployment: Deployment,
        block: suspend (SessionCredential) -> T,
    ): T {
        val credential = readCredential(deployment)
        return try {
            block(credential)
        } catch (error: SessionRejectionException) {
            if (error.rejection == SessionRejection.INVALID_SESSION) removeCredential(deployment)
            throw error
        }
    }

    private suspend fun readCredential(deployment: Deployment): SessionCredential = try {
        sessionStore.read(deployment.endpoints.api)
    } catch (error: CancellationException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(storageFailure())
    } ?: throw DataException(expiredSession())

    private suspend fun removeCredential(deployment: Deployment) {
        try {
            sessionStore.remove(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        }
    }

    private fun requireNonBlank(value: String, field: String) {
        if (value.isBlank()) {
            throw DataException(AppError(AppErrorCode.INVALID_INPUT, "$field must not be blank.", false))
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (error: SessionRejectionException) {
        OperationResult.Failure(error.error)
    } catch (_: IllegalArgumentException) {
        OperationResult.Failure(invalidResponseError())
    } catch (_: Throwable) {
        OperationResult.Failure(AppError(AppErrorCode.UNKNOWN, "The session operation could not be completed.", false))
    }

    private fun invalidResponse(): Nothing = throw DataException(invalidResponseError())

    private fun invalidResponseError(): AppError =
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid session response.", false)

    private fun expiredSession(): AppError =
        AppError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.", false)

    private fun storageFailure(): AppError =
        AppError(AppErrorCode.STORAGE_FAILURE, "Could not access secure session storage.", true)
}

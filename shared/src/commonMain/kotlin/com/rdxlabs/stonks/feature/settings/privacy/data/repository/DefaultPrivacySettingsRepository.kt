package com.rdxlabs.stonks.feature.settings.privacy.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.privacy.data.mapper.PrivacySettingsMapper
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejectionException
import com.rdxlabs.stonks.feature.settings.privacy.data.source.PrivacySettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.PrivacySettingsRepository
import kotlinx.coroutines.CancellationException

internal class DefaultPrivacySettingsRepository(
    private val remoteDataSource: PrivacySettingsRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : PrivacySettingsRepository {
    override suspend fun listBlockedUsers(deployment: Deployment): OperationResult<List<BlockedUser>> = operation {
        authenticated(deployment) { credential ->
            val current = remoteDataSource.fetchCurrentUser(deployment.endpoints.api, credential.token)
            val blockedIds = current.relations
                .filter { it.status == BLOCKED_STATUS }
                .map { it.userId.requireIdentifier() }
                .distinct()
            blockedIds.map { expectedId ->
                val user = PrivacySettingsMapper.blockedUser(
                    remoteDataSource.fetchUser(deployment.endpoints.api, credential.token, expectedId),
                )
                if (user.id != expectedId) invalidResponse()
                user
            }
        }
    }

    override suspend fun unblockUser(deployment: Deployment, userId: String): OperationResult<BlockedUser> = operation {
        val expectedId = userId.requireIdentifier()
        authenticated(deployment) { credential ->
            val user = PrivacySettingsMapper.blockedUser(
                remoteDataSource.unblockUser(deployment.endpoints.api, credential.token, expectedId),
            )
            if (user.id != expectedId) invalidResponse()
            user
        }
    }

    private suspend fun <T> authenticated(
        deployment: Deployment,
        block: suspend (SessionCredential) -> T,
    ): T {
        val credential = try {
            sessionStore.read(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        } ?: throw DataException(expiredSession())

        return try {
            block(credential)
        } catch (error: SessionRejectionException) {
            if (error.rejection == SessionRejection.INVALID_SESSION) removeCredential(deployment)
            throw error
        }
    }

    private suspend fun removeCredential(deployment: Deployment) {
        try {
            sessionStore.remove(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        }
    }

    private fun String.requireIdentifier(): String {
        if (isBlank()) throw DataException(AppError(AppErrorCode.INVALID_INPUT, "userId must not be blank.", false))
        return this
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
        OperationResult.Failure(AppError(AppErrorCode.UNKNOWN, "The privacy operation could not be completed.", false))
    }

    private fun invalidResponse(): Nothing = throw DataException(invalidResponseError())
    private fun invalidResponseError(): AppError =
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid privacy response.", false)

    private fun expiredSession(): AppError =
        AppError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.", false)

    private fun storageFailure(): AppError =
        AppError(AppErrorCode.STORAGE_FAILURE, "Could not access secure session storage.", true)

    private companion object {
        const val BLOCKED_STATUS: String = "Blocked"
    }
}

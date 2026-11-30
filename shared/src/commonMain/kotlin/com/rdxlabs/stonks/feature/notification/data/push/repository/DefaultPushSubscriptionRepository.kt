package com.rdxlabs.stonks.feature.notification.data.push.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.notification.data.push.mapper.PushSubscriptionMapper
import com.rdxlabs.stonks.feature.notification.data.push.model.PushRemoteException
import com.rdxlabs.stonks.feature.notification.data.push.model.PushSessionRejection
import com.rdxlabs.stonks.feature.notification.data.push.model.PushStorageException
import com.rdxlabs.stonks.feature.notification.data.push.source.PushRemoteDataSource
import com.rdxlabs.stonks.feature.notification.domain.push.model.PushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.repository.PushSubscriptionRepository
import kotlinx.coroutines.CancellationException

internal class DefaultPushSubscriptionRepository(
    private val remoteDataSource: PushRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : PushSubscriptionRepository {
    override suspend fun subscribe(
        deployment: Deployment,
        subscription: PushSubscription,
    ): OperationResult<Unit> = operation {
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.subscribe(apiUrl, token, PushSubscriptionMapper.toDto(subscription))
        }
    }

    override suspend fun unsubscribe(deployment: Deployment): OperationResult<Unit> = operation {
        authenticated(deployment) { apiUrl, token -> remoteDataSource.unsubscribe(apiUrl, token) }
    }

    private suspend fun <T> authenticated(
        deployment: Deployment,
        block: suspend (apiUrl: String, sessionToken: String) -> T,
    ): T {
        val credential = try {
            sessionStore.read(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw PushStorageException()
        } ?: throw PushRemoteException(expiredSession(), PushSessionRejection.INVALID_SESSION)

        return try {
            block(deployment.endpoints.api, credential.token)
        } catch (error: PushRemoteException) {
            if (error.rejection == PushSessionRejection.INVALID_SESSION) removeSession(deployment)
            throw error
        }
    }

    private suspend fun removeSession(deployment: Deployment) {
        try {
            sessionStore.remove(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw PushStorageException()
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: PushRemoteException) {
        OperationResult.Failure(error.error)
    } catch (_: PushStorageException) {
        OperationResult.Failure(storageFailure())
    } catch (_: Throwable) {
        OperationResult.Failure(AppError(AppErrorCode.UNKNOWN, "The push operation could not be completed.", false))
    }

    private fun expiredSession(): AppError =
        AppError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.", false)

    private fun storageFailure(): AppError =
        AppError(AppErrorCode.STORAGE_FAILURE, "Could not access secure session storage.", true)
}

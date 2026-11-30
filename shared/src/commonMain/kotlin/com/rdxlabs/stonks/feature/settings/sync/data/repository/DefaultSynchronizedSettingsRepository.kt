package com.rdxlabs.stonks.feature.settings.sync.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.sync.data.mapper.SynchronizedSettingsMapper
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejectionException
import com.rdxlabs.stonks.feature.settings.sync.data.source.SynchronizedSettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingEntry
import com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingsLimits
import com.rdxlabs.stonks.feature.settings.sync.domain.repository.SynchronizedSettingsRepository
import kotlinx.coroutines.CancellationException

internal class DefaultSynchronizedSettingsRepository(
    private val remoteDataSource: SynchronizedSettingsRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : SynchronizedSettingsRepository {
    override suspend fun fetch(
        deployment: Deployment,
        keys: Set<String>,
    ): OperationResult<Map<String, SynchronizedSettingEntry>> = operation {
        validateKeys(keys)
        authenticated(deployment) { credential ->
            val response = remoteDataSource.fetch(
                deployment.endpoints.api,
                credential.token,
                SynchronizedSettingsMapper.fetchRequest(keys),
            )
            if (!keys.containsAll(response.keys)) invalidResponse()
            response.mapValues { (key, dto) ->
                validateKey(key)
                if (dto.value.length > SynchronizedSettingsLimits.MAX_VALUE_LENGTH) invalidResponse()
                SynchronizedSettingsMapper.entry(dto)
            }
        }
    }

    override suspend fun set(
        deployment: Deployment,
        values: Map<String, String>,
        timestamp: Long?,
    ): OperationResult<Unit> = operation {
        validateKeys(values.keys)
        if (values.values.any { it.length > SynchronizedSettingsLimits.MAX_VALUE_LENGTH }) {
            invalidInput("Each synchronized setting value must be at most ${SynchronizedSettingsLimits.MAX_VALUE_LENGTH} characters.")
        }
        val totalLength = values.values.sumOf { it.length.toLong() }
        if (totalLength > SynchronizedSettingsLimits.MAX_TOTAL_VALUE_LENGTH) {
            invalidInput("Synchronized setting values must total at most ${SynchronizedSettingsLimits.MAX_TOTAL_VALUE_LENGTH} characters.")
        }
        authenticated(deployment) { credential ->
            remoteDataSource.set(deployment.endpoints.api, credential.token, values, timestamp)
        }
    }

    private fun validateKeys(keys: Collection<String>) {
        if (keys.size > SynchronizedSettingsLimits.MAX_KEYS_PER_REQUEST) {
            invalidInput("At most ${SynchronizedSettingsLimits.MAX_KEYS_PER_REQUEST} synchronized setting keys are allowed.")
        }
        keys.forEach(::validateKey)
    }

    private fun validateKey(key: String) {
        if (key.isBlank() || key.length > SynchronizedSettingsLimits.MAX_KEY_LENGTH) {
            invalidInput("Synchronized setting keys must contain 1 to ${SynchronizedSettingsLimits.MAX_KEY_LENGTH} characters.")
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

    private fun invalidInput(message: String): Nothing =
        throw DataException(AppError(AppErrorCode.INVALID_INPUT, message, false))

    private fun invalidResponse(): Nothing = throw DataException(invalidResponseError())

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
        OperationResult.Failure(
            AppError(
                AppErrorCode.UNKNOWN,
                "The settings sync operation could not be completed.",
                false
            )
        )
    }

    private fun invalidResponseError(): AppError =
        AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid settings sync response.", false)

    private fun expiredSession(): AppError =
        AppError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.", false)

    private fun storageFailure(): AppError =
        AppError(AppErrorCode.STORAGE_FAILURE, "Could not access secure session storage.", true)
}

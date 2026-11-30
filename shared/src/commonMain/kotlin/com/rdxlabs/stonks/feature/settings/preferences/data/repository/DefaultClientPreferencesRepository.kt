package com.rdxlabs.stonks.feature.settings.preferences.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.preferences.data.persistence.ClientPreferencesLocalDataSource
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository
import com.rdxlabs.stonks.feature.settings.preferences.domain.validation.ClientPreferencesValidationIssue
import com.rdxlabs.stonks.feature.settings.preferences.domain.validation.ClientPreferencesValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DefaultClientPreferencesRepository(
    private val localDataSource: ClientPreferencesLocalDataSource,
) : ClientPreferencesRepository {
    private val mutex = Mutex()

    override suspend fun get(): OperationResult<ClientPreferences> = storageOperation {
        mutex.withLock { localDataSource.load() }
    }

    override suspend fun replace(preferences: ClientPreferences): OperationResult<ClientPreferences> = mutex.withLock {
        val issues = ClientPreferencesValidator.validate(preferences)
        if (issues.isNotEmpty()) return@withLock invalid(issues)
        storageOperation {
            localDataSource.save(preferences)
            preferences
        }
    }

    override suspend fun update(patch: ClientPreferencesPatch): OperationResult<ClientPreferences> = storageOperation {
        mutex.withLock {
            val updated = patch.applyTo(localDataSource.load())
            val issues = ClientPreferencesValidator.validate(updated)
            if (issues.isNotEmpty()) throw InvalidClientPreferences(issues)
            localDataSource.save(updated)
            updated
        }
    }.let { result ->
        if (result is OperationResult.Failure && result.error.code == AppErrorCode.INVALID_INPUT) result else result
    }

    override suspend fun reset(): OperationResult<ClientPreferences> = storageOperation {
        mutex.withLock {
            localDataSource.clear()
            ClientPreferences.defaults()
        }
    }

    private suspend fun <T> storageOperation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: InvalidClientPreferences) {
        invalid(error.issues)
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                code = AppErrorCode.STORAGE_FAILURE,
                message = "Could not access client preferences storage.",
                retryable = true,
            ),
        )
    }

    private fun invalid(issues: List<ClientPreferencesValidationIssue>): OperationResult.Failure =
        OperationResult.Failure(
            AppError(
                code = AppErrorCode.INVALID_INPUT,
                message = issues.joinToString(prefix = "Invalid client preferences: ", separator = "; ") {
                    "${it.field} ${it.message}"
                },
                retryable = false,
            ),
        )
}

private class InvalidClientPreferences(val issues: List<ClientPreferencesValidationIssue>) : IllegalArgumentException()

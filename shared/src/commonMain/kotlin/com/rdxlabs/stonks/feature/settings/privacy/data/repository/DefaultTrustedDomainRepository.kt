package com.rdxlabs.stonks.feature.settings.privacy.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.privacy.data.mapper.TrustedDomainMapper
import com.rdxlabs.stonks.feature.settings.privacy.data.source.TrustedDomainLocalDataSource
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.TrustedDomainRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DefaultTrustedDomainRepository(
    private val localDataSource: TrustedDomainLocalDataSource,
) : TrustedDomainRepository {
    private val mutex = Mutex()

    override suspend fun getAll(): OperationResult<List<String>> = operation {
        mutex.withLock { localDataSource.load() }
    }

    override suspend fun add(host: String): OperationResult<List<String>> = operation {
        val normalized = requireHost(host)
        mutex.withLock {
            val updated = (localDataSource.load() + normalized).distinct().sorted()
            localDataSource.save(updated)
            updated
        }
    }

    override suspend fun remove(host: String): OperationResult<List<String>> = operation {
        val normalized = requireHost(host)
        mutex.withLock {
            val updated = localDataSource.load().filterNot { it == normalized }
            localDataSource.save(updated)
            updated
        }
    }

    override suspend fun clear(): OperationResult<Unit> = operation {
        mutex.withLock { localDataSource.clear() }
    }

    private fun requireHost(host: String): String {
        val normalized = TrustedDomainMapper.normalize(host)
        if (normalized.isBlank()) throw InvalidHostException
        return normalized
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (_: InvalidHostException) {
        OperationResult.Failure(AppError(AppErrorCode.INVALID_INPUT, "Trusted domain host must not be blank.", false))
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                AppErrorCode.STORAGE_FAILURE,
                "Could not access trusted-domain storage.",
                true
            )
        )
    }

    private data object InvalidHostException : IllegalArgumentException()
}

package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.data.persistence.MessageDraftLocalDataSource
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraft
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraftKey
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessageDraftRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DefaultMessageDraftRepository(
    private val localDataSource: MessageDraftLocalDataSource,
) : MessageDraftRepository {
    private val mutex = Mutex()

    override suspend fun get(key: MessageDraftKey): OperationResult<MessageDraft?> = operation {
        mutex.withLock { localDataSource.load(key) }
    }

    override suspend fun save(draft: MessageDraft): OperationResult<Unit> = operation {
        mutex.withLock {
            if (draft.isBlank()) {
                localDataSource.delete(draft.key)
            } else {
                localDataSource.save(draft)
            }
        }
    }

    override suspend fun delete(key: MessageDraftKey): OperationResult<Unit> = operation {
        mutex.withLock { localDataSource.delete(key) }
    }

    override suspend fun deleteAllForUser(deploymentUrl: String, userId: String): OperationResult<Unit> = operation {
        mutex.withLock { localDataSource.deleteAllForUser(deploymentUrl, userId) }
    }

    private fun MessageDraft.isBlank(): Boolean =
        content.isBlank() && replies.isEmpty() && attachments.isEmpty()

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                code = AppErrorCode.STORAGE_FAILURE,
                message = "Could not access message draft storage.",
                retryable = true,
            ),
        )
    }
}

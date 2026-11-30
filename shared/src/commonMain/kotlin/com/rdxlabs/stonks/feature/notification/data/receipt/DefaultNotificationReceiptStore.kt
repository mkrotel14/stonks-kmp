package com.rdxlabs.stonks.feature.notification.data.receipt

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.notification.domain.repository.NotificationReceiptStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

internal class DefaultNotificationReceiptStore(
    private val store: KeyValueStore,
    private val json: Json,
    private val maximumReceiptsPerUser: Int = MAXIMUM_RECEIPTS_PER_USER,
    private val mutex: Mutex = Mutex(),
) : NotificationReceiptStore {

    init {
        require(maximumReceiptsPerUser > 0) { "Receipt retention must be positive." }
    }

    override suspend fun claim(
        deploymentApiUrl: String,
        userId: String,
        messageId: String,
    ): OperationResult<Boolean> = storageOperation {
        mutex.withLock {
            val storageKey = NotificationReceiptStorageKeys.receipts(deploymentApiUrl, userId)
            val receipts = load(storageKey) ?: StoredNotificationReceipts()
            if (messageId in receipts.messageIds) return@withLock false

            // Entries remain oldest-to-newest so overflowing claims deterministically evict from the front.
            val retained = (receipts.messageIds + messageId).takeLast(maximumReceiptsPerUser)
            store.write(
                storageKey,
                json.encodeToString(
                    StoredNotificationReceipts.serializer(),
                    StoredNotificationReceipts(messageIds = retained),
                ),
            )
            true
        }
    }

    override suspend fun clear(
        deploymentApiUrl: String,
        userId: String,
    ): OperationResult<Unit> = storageOperation {
        mutex.withLock {
            store.remove(NotificationReceiptStorageKeys.receipts(deploymentApiUrl, userId))
        }
    }

    private suspend fun load(storageKey: String): StoredNotificationReceipts? {
        val encoded = store.read(storageKey) ?: return null
        val receipts = json.decodeFromString(StoredNotificationReceipts.serializer(), encoded)
        check(receipts.schemaVersion == StoredNotificationReceipts.SCHEMA_VERSION) {
            "Unsupported notification receipt schema version ${receipts.schemaVersion}."
        }
        check(receipts.messageIds.size <= maximumReceiptsPerUser) {
            "Notification receipt storage exceeds its retention limit."
        }
        check(receipts.messageIds.size == receipts.messageIds.distinct().size) {
            "Notification receipt storage contains duplicate message IDs."
        }
        return receipts
    }

    private suspend fun <T> storageOperation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                code = AppErrorCode.STORAGE_FAILURE,
                message = "Could not access notification receipt storage.",
                retryable = true,
            ),
        )
    }

    internal companion object {
        // A bounded recent-delivery window prevents unbounded persistence; evicted messages can be claimed again.
        const val MAXIMUM_RECEIPTS_PER_USER: Int = 1_000
    }
}

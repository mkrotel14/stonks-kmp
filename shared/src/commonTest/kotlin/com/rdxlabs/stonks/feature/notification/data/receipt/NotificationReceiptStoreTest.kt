package com.rdxlabs.stonks.feature.notification.data.receipt

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

class NotificationReceiptStoreTest {
    private val json = Json { encodeDefaults = true; explicitNulls = false; ignoreUnknownKeys = true }

    @Test
    fun concurrentClaimsAreAtomicAndOnlyOneClaimantWins() = runTest {
        val keyValueStore = InMemoryKeyValueStore(yieldDuringOperations = true)
        val receipts = DefaultNotificationReceiptStore(keyValueStore, json)

        val results = (0 until 50).map {
            async { receipts.claim("https://api.example", "user", "message").success() }
        }.awaitAll()

        assertEquals(1, results.count { it })
        assertEquals(1, keyValueStore.maximumConcurrentOperations)
        assertEquals(false, receipts.claim("https://api.example", "user", "message").success())
    }

    @Test
    fun twoFactoryInstancesSharingAStoreClaimAtomically() = runTest {
        val keyValueStore = InMemoryKeyValueStore(yieldDuringOperations = true)
        val first = NotificationReceiptStoreFactory.create(keyValueStore)
        val second = NotificationReceiptStoreFactory.create(keyValueStore)

        val repeatedResults = (0 until 50).map { index ->
            async {
                val receipts = if (index % 2 == 0) first else second
                receipts.claim("deployment", "user", "same-message").success()
            }
        }.awaitAll()
        assertEquals(1, repeatedResults.count { it })

        val messageIds = (0 until 50).map { "message-$it" }
        assertTrue(messageIds.mapIndexed { index, messageId ->
            async {
                val receipts = if (index % 2 == 0) first else second
                receipts.claim("deployment", "user", messageId).success()
            }
        }.awaitAll().all { it })
        assertTrue(messageIds.mapIndexed { index, messageId ->
            async {
                val receipts = if (index % 2 == 0) second else first
                receipts.claim("deployment", "user", messageId).success()
            }
        }.awaitAll().none { it })
        assertEquals(1, keyValueStore.maximumConcurrentOperations)
    }

    @Test
    fun concurrentDistinctClaimsDoNotLoseUpdates() = runTest {
        val receipts = DefaultNotificationReceiptStore(InMemoryKeyValueStore(yieldDuringOperations = true), json)
        val messageIds = (0 until 50).map { "message-$it" }

        assertTrue(messageIds.map { messageId ->
            async { receipts.claim("deployment", "user", messageId).success() }
        }.awaitAll().all { it })
        assertTrue(messageIds.map { messageId ->
            async { receipts.claim("deployment", "user", messageId).success() }
        }.awaitAll().none { it })
    }

    @Test
    fun deploymentUserAndMessageIdentityIsIsolatedWithoutKeyCollisions() = runTest {
        val keyValueStore = InMemoryKeyValueStore()
        val receipts = NotificationReceiptStoreFactory.create(keyValueStore)
        val identities = listOf(
            Triple("a.b", "c", "message"),
            Triple("a", "b.c", "message"),
            Triple("a.b", "other", "message"),
            Triple("other", "c", "message"),
            Triple("a.b", "c", "other-message"),
        )

        identities.forEach { (deployment, user, message) ->
            assertEquals(true, receipts.claim(deployment, user, message).success())
        }
        identities.forEach { (deployment, user, message) ->
            assertEquals(false, receipts.claim(deployment, user, message).success())
        }
        assertEquals(4, keyValueStore.values.size)

        receipts.clear("a.b", "c").success()
        assertEquals(true, receipts.claim("a.b", "c", "message").success())
        assertEquals(false, receipts.claim("a.b", "other", "message").success())
        assertEquals(false, receipts.claim("other", "c", "message").success())
    }

    @Test
    fun boundedRetentionEvictsOldestClaimFirst() = runTest {
        val receipts = DefaultNotificationReceiptStore(
            store = InMemoryKeyValueStore(),
            json = json,
            maximumReceiptsPerUser = 3,
        )

        listOf("one", "two", "three", "four").forEach { messageId ->
            assertEquals(true, receipts.claim("deployment", "user", messageId).success())
        }

        assertEquals(false, receipts.claim("deployment", "user", "two").success())
        assertEquals(false, receipts.claim("deployment", "user", "four").success())
        assertEquals(true, receipts.claim("deployment", "user", "one").success())
        assertEquals(true, receipts.claim("deployment", "user", "two").success())
    }

    @Test
    fun factoryRetainsExactlyTheNewestThousandClaimsAsARecentDeliveryWindow() = runTest {
        val receipts = NotificationReceiptStoreFactory.create(InMemoryKeyValueStore())

        repeat(1_001) { index ->
            assertEquals(true, receipts.claim("deployment", "user", "message-$index").success())
        }

        assertEquals(false, receipts.claim("deployment", "user", "message-1").success())
        assertEquals(false, receipts.claim("deployment", "user", "message-1000").success())
        assertEquals(true, receipts.claim("deployment", "user", "message-0").success())
    }

    @Test
    fun malformedFutureAndInvalidStoredDataFailClaimsButClearRecoversStorage() = runTest {
        val storageKey = NotificationReceiptStorageKeys.receipts("deployment", "user")
        val invalidValues = listOf(
            "not-json",
            """{"schemaVersion":"one","messageIds":[]}""",
            """{"schemaVersion":2,"messageIds":[]}""",
            """{"schemaVersion":1,"messageIds":["same","same"]}""",
            """{"schemaVersion":1,"messageIds":["one","two","three","four"]}""",
        )

        invalidValues.forEach { invalid ->
            val keyValueStore = InMemoryKeyValueStore().apply { values[storageKey] = invalid }
            val receipts = DefaultNotificationReceiptStore(keyValueStore, json, maximumReceiptsPerUser = 3)

            assertStorageFailure(receipts.claim("deployment", "user", "new"))
            assertEquals(invalid, keyValueStore.values[storageKey])

            receipts.clear("deployment", "user").success()
            assertTrue(storageKey !in keyValueStore.values)
            assertEquals(true, receipts.claim("deployment", "user", "new").success())
        }
    }

    @Test
    fun keyValueStoreFailuresBecomeStorageFailures() = runTest {
        val receipts = NotificationReceiptStoreFactory.create(ThrowingKeyValueStore(IllegalStateException("disk")))

        assertStorageFailure(receipts.claim("deployment", "user", "message"))
        assertStorageFailure(receipts.clear("deployment", "user"))
    }

    @Test
    fun cancellationFromStoragePropagates() = runTest {
        val cancellation = CancellationException("cancelled")
        val receipts = NotificationReceiptStoreFactory.create(ThrowingKeyValueStore(cancellation))

        try {
            receipts.claim("deployment", "user", "message")
            fail("Expected claim cancellation to propagate.")
        } catch (actual: CancellationException) {
            assertEquals(cancellation, actual)
        }

        try {
            receipts.clear("deployment", "user")
            fail("Expected clear cancellation to propagate.")
        } catch (actual: CancellationException) {
            assertEquals(cancellation, actual)
        }
    }

    private fun <T> OperationResult<T>.success(): T = assertIs<OperationResult.Success<T>>(this).value

    private fun assertStorageFailure(result: OperationResult<*>) {
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(result).error.code)
    }
}

private class InMemoryKeyValueStore(
    private val yieldDuringOperations: Boolean = false,
) : KeyValueStore {
    val values = mutableMapOf<String, String>()
    var maximumConcurrentOperations: Int = 0
    private var activeOperations: Int = 0

    override suspend fun read(key: String): String? = operation { values[key] }

    override suspend fun write(key: String, value: String) {
        operation { values[key] = value }
    }

    override suspend fun remove(key: String) {
        operation { values.remove(key) }
    }

    private suspend fun <T> operation(block: () -> T): T {
        activeOperations++
        maximumConcurrentOperations = maxOf(maximumConcurrentOperations, activeOperations)
        return try {
            if (yieldDuringOperations) yield()
            block()
        } finally {
            activeOperations--
        }
    }
}

private class ThrowingKeyValueStore(
    private val error: Throwable,
) : KeyValueStore {
    override suspend fun read(key: String): String? = throw error
    override suspend fun write(key: String, value: String): Unit = throw error
    override suspend fun remove(key: String): Unit = throw error
}

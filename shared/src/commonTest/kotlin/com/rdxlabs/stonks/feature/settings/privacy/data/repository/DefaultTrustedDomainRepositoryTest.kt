package com.rdxlabs.stonks.feature.settings.privacy.data.repository

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.settings.privacy.data.source.TrustedDomainLocalDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs

class DefaultTrustedDomainRepositoryTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun addNormalizesDeduplicatesAndSortsHosts() = runTest {
        val store = TrustedDomainStore()
        val repository = repository(store)

        repository.add("  B.Example. ")
        repository.add("a.example")
        val result = repository.add("b.example")

        assertEquals(listOf("a.example", "b.example"), assertIs<OperationResult.Success<List<String>>>(result).value)
    }

    @Test
    fun malformedOrInvalidStoredDataLoadsAsEmpty() = runTest {
        listOf("not-json", "{}", """{"hosts":["valid.example",""]}""").forEach { encoded ->
            val store = TrustedDomainStore().apply { values[TrustedDomainLocalDataSource.STORAGE_KEY] = encoded }
            assertEquals(emptyList(), assertIs<OperationResult.Success<List<String>>>(repository(store).getAll()).value)
        }
    }

    @Test
    fun removeNormalizesAndClearRemovesStorageKey() = runTest {
        val store = TrustedDomainStore()
        val repository = repository(store)
        repository.add("one.example")
        repository.add("two.example")

        assertEquals(
            listOf("two.example"),
            assertIs<OperationResult.Success<List<String>>>(repository.remove(" ONE.EXAMPLE. ")).value
        )
        assertIs<OperationResult.Success<Unit>>(repository.clear())
        assertFalse(TrustedDomainLocalDataSource.STORAGE_KEY in store.values)
    }

    @Test
    fun blankInputAndStorageFailureAreTyped() = runTest {
        assertEquals(AppErrorCode.INVALID_INPUT, failure(repository(TrustedDomainStore()).add(" ... ")))
        val throwing = object : KeyValueStore {
            override suspend fun read(key: String): String? = error("disk")
            override suspend fun write(key: String, value: String) = error("disk")
            override suspend fun remove(key: String) = error("disk")
        }
        assertEquals(AppErrorCode.STORAGE_FAILURE, failure(repository(throwing).getAll()))
    }

    @Test
    fun concurrentReadModifyWriteIsMutexSerialized() = runTest {
        val store = TrustedDomainStore(yieldDuringOperations = true)
        val repository = repository(store)
        (0 until 20).map { async { repository.add("$it.example") } }.awaitAll()

        assertEquals(1, store.maximumConcurrentOperations)
        assertEquals(20, assertIs<OperationResult.Success<List<String>>>(repository.getAll()).value.size)
    }

    @Test
    fun cancellationIsPreserved() = runTest {
        val cancelling = object : KeyValueStore {
            override suspend fun read(key: String): String? = throw CancellationException("cancel")
            override suspend fun write(key: String, value: String) = Unit
            override suspend fun remove(key: String) = Unit
        }
        assertFailsWith<CancellationException> { repository(cancelling).getAll() }
    }

    private fun repository(store: KeyValueStore) =
        DefaultTrustedDomainRepository(TrustedDomainLocalDataSource(store, json))

    private fun failure(result: OperationResult<*>): AppErrorCode = assertIs<OperationResult.Failure>(result).error.code
}

private class TrustedDomainStore(
    private val yieldDuringOperations: Boolean = false,
) : KeyValueStore {
    val values: MutableMap<String, String> = mutableMapOf()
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

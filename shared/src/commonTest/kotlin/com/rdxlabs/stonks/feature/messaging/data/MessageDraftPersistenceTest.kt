package com.rdxlabs.stonks.feature.messaging.data

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.messaging.data.persistence.MessageDraftLocalDataSource
import com.rdxlabs.stonks.feature.messaging.data.persistence.MessageDraftStorageKeys
import com.rdxlabs.stonks.feature.messaging.data.repository.DefaultMessageDraftRepository
import com.rdxlabs.stonks.feature.messaging.domain.model.DraftAttachment
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraft
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraftKey
import com.rdxlabs.stonks.feature.messaging.domain.model.ReplyIntent
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessageDraftPersistenceTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun fullDraftRoundTripsVersionWithoutLeakingLocalAttachmentReferences() = runTest {
        val store = InMemoryKeyValueStore()
        val source = MessageDraftLocalDataSource(store, json)
        val key = MessageDraftKey("https://one.example/api", "user", "channel")
        val draft = MessageDraft(
            key = key,
            version = 7,
            content = "hello",
            replies = listOf(ReplyIntent("message", mentionAuthor = true, failIfNotExists = false)),
            attachments = listOf(
                DraftAttachment(
                    "content://private/device/path",
                    "photo.png",
                    "image/png",
                    42,
                    "uploaded"
                )
            ),
            updatedAt = "2026-01-01T00:00:00Z",
        )

        source.save(draft)
        val encoded = store.values.getValue(MessageDraftStorageKeys.draft(key))
        assertFalse("content://private/device/path" in encoded)
        assertTrue("photo.png" in encoded)
        val restored = requireNotNull(source.load(key))
        assertEquals(7, restored.version)
        assertEquals("hello", restored.content)
        assertEquals(draft.replies, restored.replies)
        assertEquals("", restored.attachments.single().localReference)
        assertEquals("uploaded", restored.attachments.single().uploadedAttachmentId)
    }

    @Test
    fun keysAndDeletionAreIsolatedByDeploymentUserAndChannel() = runTest {
        val store = InMemoryKeyValueStore()
        val source = MessageDraftLocalDataSource(store, json)
        val keys = listOf(
            MessageDraftKey("https://one.example/api", "user-a", "channel-a"),
            MessageDraftKey("https://one.example/api", "user-a", "channel-b"),
            MessageDraftKey("https://one.example/api", "user-b", "channel-a"),
            MessageDraftKey("https://two.example/api", "user-a", "channel-a"),
        )
        keys.forEachIndexed { index, key -> source.save(draft(key, "draft-$index", index)) }

        keys.forEachIndexed { index, key -> assertEquals("draft-$index", source.load(key)?.content) }
        assertEquals(4, keys.map(MessageDraftStorageKeys::draft).toSet().size)

        source.delete(keys[0])
        assertNull(source.load(keys[0]))
        assertEquals("draft-1", source.load(keys[1])?.content)

        source.deleteAllForUser("https://one.example/api", "user-a")
        assertNull(source.load(keys[1]))
        assertEquals("draft-2", source.load(keys[2])?.content)
        assertEquals("draft-3", source.load(keys[3])?.content)
    }

    @Test
    fun blankDraftDeletesWhileReplyOrAttachmentOnlyDraftsPersist() = runTest {
        val store = InMemoryKeyValueStore()
        val repository = DefaultMessageDraftRepository(MessageDraftLocalDataSource(store, json))
        val key = MessageDraftKey("deployment", "user", "channel")
        repository.save(draft(key, "saved", 0))
        assertTrue(MessageDraftStorageKeys.draft(key) in store.values)

        repository.save(draft(key, "   ", 1))
        assertFalse(MessageDraftStorageKeys.draft(key) in store.values)

        repository.save(draft(key, "", 2).copy(replies = listOf(ReplyIntent("message"))))
        assertTrue(MessageDraftStorageKeys.draft(key) in store.values)
        repository.save(draft(key, "", 3))
        repository.save(
            draft(key, "", 4).copy(attachments = listOf(DraftAttachment("local", "file", "text/plain", 1))),
        )
        assertTrue(MessageDraftStorageKeys.draft(key) in store.values)
    }

    @Test
    fun retentionKeepsExactlyTheHundredMostRecentDraftsPerUser() = runTest {
        val store = InMemoryKeyValueStore()
        val source = MessageDraftLocalDataSource(store, json)
        repeat(101) { index ->
            val key = MessageDraftKey("deployment", "user", "channel-$index")
            source.save(draft(key, "$index", index))
        }

        assertNull(source.load(MessageDraftKey("deployment", "user", "channel-0")))
        assertEquals("100", source.load(MessageDraftKey("deployment", "user", "channel-100"))?.content)
        assertEquals(100, store.values.keys.count { ".record." in it })

        val otherUser = MessageDraftKey("deployment", "other", "channel-0")
        source.save(draft(otherUser, "other", 0))
        assertEquals("other", source.load(otherUser)?.content)
        assertEquals(101, store.values.keys.count { ".record." in it })
    }

    @Test
    fun malformedAndUnsupportedDraftOrIndexDataBecomeStorageFailures() = runTest {
        val key = MessageDraftKey("deployment", "user", "channel")
        suspend fun loadFailure(value: String): OperationResult<*> {
            val store = InMemoryKeyValueStore().apply { values[MessageDraftStorageKeys.draft(key)] = value }
            return DefaultMessageDraftRepository(MessageDraftLocalDataSource(store, json)).get(key)
        }
        listOf(
            "not-json",
            """{"schemaVersion":"one"}""",
            """{"schemaVersion":2,"updatedAt":"now"}"""
        ).forEach { value ->
            assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(loadFailure(value)).error.code)
        }

        val badIndexStore = InMemoryKeyValueStore().apply {
            values[MessageDraftStorageKeys.index(key.deploymentUrl, key.userId)] =
                """{"schemaVersion":2,"entries":[]}"""
        }
        val result = DefaultMessageDraftRepository(MessageDraftLocalDataSource(badIndexStore, json))
            .save(draft(key, "content", 1))
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(result).error.code)

        val throwing = object : KeyValueStore {
            override suspend fun read(key: String): String? = error("disk")
            override suspend fun write(key: String, value: String) = error("disk")
            override suspend fun remove(key: String) = error("disk")
        }
        val storageFailure = DefaultMessageDraftRepository(MessageDraftLocalDataSource(throwing, json)).get(key)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(storageFailure).error.code)
    }

    @Test
    fun repositorySerializesConcurrentAccessToProtectIndexUpdates() = runTest {
        val store = InMemoryKeyValueStore(yieldDuringOperations = true)
        val repository = DefaultMessageDraftRepository(MessageDraftLocalDataSource(store, json))
        val keys = (0 until 20).map { MessageDraftKey("deployment", "user", "channel-$it") }

        keys.mapIndexed { index, key -> async { repository.save(draft(key, "$index", index)) } }.awaitAll()
        val loaded = keys.map { key -> async { repository.get(key) } }.awaitAll()

        assertEquals(1, store.maximumConcurrentOperations)
        assertTrue(loaded.all { it is OperationResult.Success && it.value != null })
        assertEquals(20, store.values.keys.count { ".record." in it })
    }

    private fun draft(key: MessageDraftKey, content: String, second: Int): MessageDraft = MessageDraft(
        key = key,
        content = content,
        updatedAt = "2026-01-01T${(second / 60).toString().padStart(2, '0')}:${
            (second % 60).toString().padStart(2, '0')
        }:00Z",
    )
}

private class InMemoryKeyValueStore(
    private val yieldDuringOperations: Boolean = false,
) : KeyValueStore {
    val values = mutableMapOf<String, String>()
    var maximumConcurrentOperations = 0
    private var activeOperations = 0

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

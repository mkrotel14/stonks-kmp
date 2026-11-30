package com.rdxlabs.stonks.feature.messaging.data

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.messaging.data.repository.DefaultAttachmentRepository
import com.rdxlabs.stonks.feature.messaging.data.repository.DefaultMessagingRepository
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MessagingRepositoriesTest {
    private val deployment = MessagingDataTestFixtures.deployment()
    private val channelId = "C0".repeat(13)
    private val messageId = "M0".repeat(13)
    private val otherMessageId = "N0".repeat(13)
    private val userId = "U0".repeat(13)

    @Test
    fun messagingRepositoryRoutesEveryOperationAndMapsResponses() = runTest {
        val remote = FakeMessagingRemoteDataSource()
        val repository = DefaultMessagingRepository(remote, authenticatedStore())

        assertEquals(
            "message",
            assertIs<OperationResult.Success<*>>(
                repository.fetchMessages(deployment, channelId, MessageQuery.History())
            ).value.let { assertIs<com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage>(it).messages.single().id })
        repository.fetchMessage(deployment, channelId, messageId)
        repository.searchMessages(deployment, channelId, MessageSearchRequest(query = "term"))
        repository.sendMessage(deployment, SendMessageRequest(channelId, content = "hello", idempotencyKey = "key"))
        repository.editMessage(deployment, channelId, messageId, EditMessageRequest(content = "edit"))
        repository.deleteMessage(deployment, channelId, messageId)
        repository.deleteMessages(deployment, channelId, listOf(messageId, otherMessageId))
        repository.setPinned(deployment, channelId, messageId, true)
        repository.acknowledge(deployment, channelId, messageId)
        repository.addReaction(deployment, channelId, messageId, "🔥")
        repository.removeReaction(deployment, channelId, messageId, "🔥", ReactionRemoval.User(userId))
        repository.clearReactions(deployment, channelId, messageId)

        assertEquals(
            listOf(
                "fetchMessages",
                "fetchMessage",
                "searchMessages",
                "sendMessage",
                "editMessage",
                "deleteMessage",
                "deleteMessages",
                "setPinned",
                "acknowledge",
                "addReaction",
                "removeReaction",
                "clearReactions"
            ),
            remote.calls,
        )
    }

    @Test
    fun validationRunsBeforeSessionAndNetworkForMessagingOperations() = runTest {
        val remote = FakeMessagingRemoteDataSource()
        val store = FakeMessagingSessionStore()
        val repository = DefaultMessagingRepository(remote, store)
        val results = listOf(
            repository.fetchMessages(deployment, "", MessageQuery.History(limit = 0)),
            repository.fetchMessage(deployment, "channel", ""),
            repository.searchMessages(deployment, "", MessageSearchRequest(limit = 0)),
            repository.sendMessage(deployment, SendMessageRequest("", idempotencyKey = "")),
            repository.editMessage(deployment, "", "", EditMessageRequest()),
            repository.deleteMessage(deployment, "", ""),
            repository.deleteMessages(deployment, "", emptyList()),
            repository.addReaction(deployment, "", "", ""),
            repository.removeReaction(deployment, channelId, messageId, "🔥", ReactionRemoval.User("")),
        )

        results.forEach { assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(it).error.code) }
        assertEquals(0, store.reads)
        assertTrue(remote.calls.isEmpty())
    }

    @Test
    fun missingAndFailedStorageAreTypedAndCancellationPropagates() = runTest {
        val remote = FakeMessagingRemoteDataSource()
        val missing = DefaultMessagingRepository(remote, FakeMessagingSessionStore())
            .fetchMessage(deployment, channelId, messageId)
        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(missing).error.code)
        assertTrue(remote.calls.isEmpty())

        val failedStore = FakeMessagingSessionStore().apply { readFailure = IllegalStateException("disk") }
        val failed = DefaultMessagingRepository(remote, failedStore).fetchMessage(deployment, channelId, messageId)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(failed).error.code)

        val cancelledStore = FakeMessagingSessionStore().apply { readFailure = CancellationException("cancel") }
        assertFailsWith<CancellationException> {
            DefaultMessagingRepository(remote, cancelledStore).fetchMessage(deployment, channelId, messageId)
        }
    }

    @Test
    fun unauthorizedFailuresRemoveOnlyCurrentCredentialAndCleanupFailuresAreVisible() = runTest {
        val other = "https://other.example/api"
        val store = authenticatedStore().apply { credentials[other] = SessionCredential("other-token", "other") }
        val remote = FakeMessagingRemoteDataSource().apply {
            failure = DataException(AppError(AppErrorCode.UNAUTHORIZED, "expired", false))
        }
        val result = DefaultMessagingRepository(remote, store).fetchMessage(deployment, channelId, messageId)
        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(result).error.code)
        assertEquals(listOf(deployment.endpoints.api), store.removedKeys)
        assertEquals("other-token", store.credentials[other]?.token)

        val failingCleanup = authenticatedStore().apply { removeFailure = IllegalStateException("disk") }
        val cleanupResult =
            DefaultMessagingRepository(remote, failingCleanup).fetchMessage(deployment, channelId, messageId)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(cleanupResult).error.code)
    }

    @Test
    fun attachmentValidationAndCapabilityChecksHappenBeforeSessionOrNetworkAndAlwaysClose() = runTest {
        val remote = FakeMessagingRemoteDataSource()
        val store = FakeMessagingSessionStore()
        val oversized = TestAttachmentSource(sizeBytes = 11, chunks = emptyList())
        val invalid = DefaultAttachmentRepository(remote, store)
            .uploadMessageAttachment(MessagingDataTestFixtures.deployment(attachmentLimit = 10), oversized) {}
        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(invalid).error.code)
        assertEquals(1, oversized.closeCalls)
        assertEquals(0, store.reads)
        assertTrue(remote.calls.isEmpty())

        val unsupported = TestAttachmentSource(sizeBytes = 1, chunks = listOf(byteArrayOf(1)))
        val unsupportedResult = DefaultAttachmentRepository(remote, store)
            .uploadMessageAttachment(MessagingDataTestFixtures.deployment(autumnUrl = null), unsupported) {}
        assertEquals(AppErrorCode.INCOMPATIBLE_SERVER, assertIs<OperationResult.Failure>(unsupportedResult).error.code)
        assertEquals(1, unsupported.closeCalls)
        assertEquals(0, store.reads)
    }

    @Test
    fun attachmentSuccessFailureCancellationUnauthorizedAndCloseSemanticsAreDeterministic() = runTest {
        val successful = TestAttachmentSource(sizeBytes = 3, chunks = listOf("abc".encodeToByteArray()))
        val success = DefaultAttachmentRepository(FakeMessagingRemoteDataSource(), authenticatedStore())
            .uploadMessageAttachment(deployment, successful) {}
        val upload = assertIs<OperationResult.Success<*>>(success).value
        assertEquals(
            "attachment",
            assertIs<com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadResult>(upload).attachmentId
        )
        assertEquals(1, successful.closeCalls)

        val primaryRemote = FakeMessagingRemoteDataSource().apply { failure = IllegalStateException("remote") }
        val closeAlsoFails =
            TestAttachmentSource(sizeBytes = 1, chunks = emptyList(), closeFailure = IllegalStateException("close"))
        val primaryResult = DefaultAttachmentRepository(primaryRemote, authenticatedStore())
            .uploadMessageAttachment(deployment, closeAlsoFails) {}
        assertEquals(AppErrorCode.SERVER_FAILURE, assertIs<OperationResult.Failure>(primaryResult).error.code)
        assertEquals(1, closeAlsoFails.closeCalls)

        val closeOnlyFails =
            TestAttachmentSource(sizeBytes = 1, chunks = emptyList(), closeFailure = IllegalStateException("close"))
        val closeResult = DefaultAttachmentRepository(FakeMessagingRemoteDataSource(), authenticatedStore())
            .uploadMessageAttachment(deployment, closeOnlyFails) {}
        assertEquals(AppErrorCode.SERVER_FAILURE, assertIs<OperationResult.Failure>(closeResult).error.code)

        val unauthorizedStore = authenticatedStore()
        val unauthorizedRemote = FakeMessagingRemoteDataSource().apply {
            failure = DataException(AppError(AppErrorCode.UNAUTHORIZED, "expired", false))
        }
        val unauthorizedSource = TestAttachmentSource(sizeBytes = 1, chunks = emptyList())
        val unauthorized = DefaultAttachmentRepository(unauthorizedRemote, unauthorizedStore)
            .uploadMessageAttachment(deployment, unauthorizedSource) {}
        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(unauthorized).error.code)
        assertEquals(listOf(deployment.endpoints.api), unauthorizedStore.removedKeys)
        assertEquals(1, unauthorizedSource.closeCalls)

        val cancelledRemote = FakeMessagingRemoteDataSource().apply { failure = CancellationException("cancel") }
        val cancelledSource = TestAttachmentSource(sizeBytes = 1, chunks = emptyList())
        assertFailsWith<CancellationException> {
            DefaultAttachmentRepository(cancelledRemote, authenticatedStore())
                .uploadMessageAttachment(deployment, cancelledSource) {}
        }
        assertEquals(1, cancelledSource.closeCalls)
    }

    private fun authenticatedStore(): FakeMessagingSessionStore = FakeMessagingSessionStore().apply {
        credentials[deployment.endpoints.api] = SessionCredential(MessagingDataTestFixtures.TOKEN, "session")
    }
}

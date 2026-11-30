package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MessagingUseCasesTest {
    private val f = MessagingUseCaseFixtures

    @Test
    fun authorizedUseCasesRouteExactOperationsAndArgumentsToRepository() = runTest {
        val repository = FakeMessagingRepository()
        val snapshot = f.snapshot(
            Permission.VIEW_CHANNEL,
            Permission.READ_MESSAGE_HISTORY,
            Permission.SEND_MESSAGE,
            Permission.MANAGE_MESSAGES,
            Permission.REACT,
        )
        val ids = listOf(f.MESSAGE_ID, "message-2")
        val removal = ReactionRemoval.User(f.OTHER_USER_ID)

        FetchMessagesUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.query)
        FetchMessageUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID)
        SearchMessagesUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.search)
        SendMessageUseCase(repository)(f.deployment, snapshot, f.send)
        EditMessageUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID, f.edit, f.message)
        DeleteMessageUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID, f.message)
        DeleteMessagesUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, ids)
        SetPinnedUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID, true)
        AcknowledgeUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID)
        AddReactionUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID, "😀")
        RemoveReactionUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID, "😀", removal)
        ClearReactionsUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID)

        assertEquals(
            listOf(
                "fetchMessages", "fetchMessage", "searchMessages", "sendMessage", "editMessage", "deleteMessage",
                "deleteMessages", "setPinned", "acknowledge", "addReaction", "removeReaction", "clearReactions",
            ),
            repository.calls.map(FakeMessagingRepository.Call::operation),
        )
        assertEquals(listOf(f.deployment, f.CHANNEL_ID, f.query), repository.calls[0].arguments)
        assertEquals(listOf(f.deployment, f.send), repository.calls[3].arguments)
        assertEquals(listOf(f.deployment, f.CHANNEL_ID, f.MESSAGE_ID, f.edit), repository.calls[4].arguments)
        assertEquals(listOf(f.deployment, f.CHANNEL_ID, ids), repository.calls[6].arguments)
        assertEquals(listOf(f.deployment, f.CHANNEL_ID, f.MESSAGE_ID, "😀", removal), repository.calls[10].arguments)
    }

    @Test
    fun deniedPermissionsPreventEveryRepositoryOperation() = runTest {
        val repository = FakeMessagingRepository()
        val denied = f.snapshot()
        val calls: List<suspend () -> OperationResult<*>> = listOf(
            { FetchMessagesUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.query) },
            { FetchMessageUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID) },
            { SearchMessagesUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.search) },
            { SendMessageUseCase(repository)(f.deployment, denied, f.send) },
            { EditMessageUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID, f.edit, f.message) },
            { DeleteMessageUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID, f.message) },
            { DeleteMessagesUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, listOf(f.MESSAGE_ID)) },
            { SetPinnedUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID, true) },
            { AcknowledgeUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID) },
            { AddReactionUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID, "😀") },
            { RemoveReactionUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID, "😀") },
            { ClearReactionsUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.MESSAGE_ID) },
        )
        calls.forEach { call ->
            assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(call()).error.code)
        }
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun missingChannelReturnsNotFoundWithoutCallingRepository() = runTest {
        val repository = FakeMessagingRepository()
        val snapshot = f.snapshot(Permission.VIEW_CHANNEL, Permission.READ_MESSAGE_HISTORY)
        val result = FetchMessagesUseCase(repository)(f.deployment, snapshot, "missing", f.query)
        assertEquals(AppErrorCode.NOT_FOUND, assertIs<OperationResult.Failure>(result).error.code)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun repositoryFailuresAreReturnedUnchangedAcrossReadAndMutationUseCases() = runTest {
        val repository = FakeMessagingRepository().apply { failure = FakeMessagingRepository.expectedFailure }
        val snapshot = f.snapshot(
            Permission.VIEW_CHANNEL,
            Permission.READ_MESSAGE_HISTORY,
            Permission.SEND_MESSAGE,
            Permission.REACT,
        )
        val fetch = FetchMessagesUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.query)
        val send = SendMessageUseCase(repository)(f.deployment, snapshot, f.send)
        val reaction = AddReactionUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID, f.MESSAGE_ID, "😀")

        assertSame(FakeMessagingRepository.expectedFailure, fetch)
        assertSame(FakeMessagingRepository.expectedFailure, send)
        assertSame(FakeMessagingRepository.expectedFailure, reaction)
        assertEquals(listOf("fetchMessages", "sendMessage", "addReaction"), repository.calls.map { it.operation })
    }

    @Test
    fun repositoryCancellationPropagatesWithoutTranslation() = runTest {
        val cancellation = CancellationException("cancelled")
        val repository = FakeMessagingRepository().apply { throwable = cancellation }
        val snapshot = f.snapshot(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE)

        val thrown = assertFailsWith<CancellationException> {
            SendMessageUseCase(repository)(f.deployment, snapshot, f.send)
        }
        assertEquals("cancelled", thrown.message)
        assertEquals(listOf("sendMessage"), repository.calls.map { it.operation })
    }
}

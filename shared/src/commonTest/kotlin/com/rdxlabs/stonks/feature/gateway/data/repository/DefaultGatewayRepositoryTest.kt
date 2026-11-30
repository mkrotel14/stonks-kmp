package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolMessage
import com.rdxlabs.stonks.feature.gateway.data.source.GatewayConnection
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionFailureReason
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionPhase
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayEvent
import com.rdxlabs.stonks.feature.gateway.domain.model.ReconnectPolicy
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultGatewayRepositoryTest {
    private val deployment = GatewayRepositoryFixtures.deployment()
    private val credential = SessionCredential("secret-token", "session-id")

    @Test
    fun missingCredentialEndsInAuthenticationFailureWithoutConnecting() = runTest {
        val remote = FakeGatewayRemoteDataSource(emptyList())
        val repository = repository(remote, FakeGatewaySessionStore())

        repository.start(deployment)
        runCurrent()

        assertEquals(ConnectionPhase.FAILED, repository.status.value.phase)
        assertEquals(ConnectionFailureReason.AUTHENTICATION_FAILED, repository.status.value.reason)
        assertTrue(remote.tokens.isEmpty())
    }

    @Test
    fun authenticatedReadyAndEventsPublishNormalizedState() = runTest {
        val connection = FakeGatewayConnection()
        val repository = repository(remote(connection), storeWithCredential())
        val receivedEvents = mutableListOf<GatewayEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.events.toList(receivedEvents) }

        repository.start(deployment)
        runCurrent()
        connection.emit(GatewayProtocolMessage.Authenticated)
        connection.emit(GatewayRepositoryFixtures.ready())
        runCurrent()

        assertEquals(ConnectionPhase.READY, repository.status.value.phase)
        assertEquals("current-user", repository.snapshot.value?.currentUser?.id)
        assertTrue(repository.snapshot.value?.currentUser?.online == true)

        val event: GatewayEvent = GatewayEvent.TypingStarted("channel-1", "user-2")
        connection.emit(GatewayProtocolMessage.Event(event))
        runCurrent()

        assertEquals(setOf("user-2"), repository.snapshot.value?.typingUsers?.get("channel-1"))
        assertEquals(1, repository.snapshot.value?.sequence)
        assertEquals(listOf(event), receivedEvents)
    }

    @Test
    fun messagingMutationsPublishOnDedicatedRepositoryFlow() = runTest {
        val connection = FakeGatewayConnection()
        val repository = repository(remote(connection), storeWithCredential())
        val receivedMutations = mutableListOf<MessagingGatewayMutation>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.messagingEvents.toList(receivedMutations)
        }
        repository.start(deployment)
        runCurrent()

        val mutation: MessagingGatewayMutation = MessagingGatewayMutation.Deleted("channel-1", "message-1")
        connection.emit(GatewayProtocolMessage.MessagingMutation(mutation))
        runCurrent()

        assertEquals(listOf(mutation), receivedMutations)
    }

    @Test
    fun retryableConnectionFailureReconnectsWithBoundedPolicyDelay() = runTest {
        val connection = FakeGatewayConnection()
        val remote = FakeGatewayRemoteDataSource(
            listOf(Result.failure(IllegalStateException("offline")), Result.success(connection)),
        )
        val delays = mutableListOf<Long>()
        val repository = repository(remote, storeWithCredential()) { delays += it }

        repository.start(deployment)
        runCurrent()

        assertEquals(listOf(10L), delays)
        assertEquals(2, remote.tokens.size)
        assertEquals(ConnectionPhase.RECONNECTING, repository.status.value.phase)
        assertEquals(2, repository.status.value.attempt)

        connection.emit(GatewayProtocolMessage.Authenticated)
        runCurrent()
        assertEquals(ConnectionPhase.AUTHENTICATED, repository.status.value.phase)
    }

    @Test
    fun startingNewGenerationClosesOldConnectionAndSuppressesItsEvents() = runTest {
        val first = FakeGatewayConnection()
        val second = FakeGatewayConnection()
        val repository = repository(
            FakeGatewayRemoteDataSource(listOf(Result.success(first), Result.success(second))),
            storeWithCredential(),
        )

        repository.start(deployment)
        runCurrent()
        repository.start(deployment)
        runCurrent()

        assertTrue(first.closed)
        first.emit(GatewayRepositoryFixtures.ready("stale-user"))
        second.emit(GatewayRepositoryFixtures.ready("current-user"))
        runCurrent()

        assertEquals("current-user", repository.snapshot.value?.currentUser?.id)
        assertEquals(ConnectionPhase.READY, repository.status.value.phase)
    }

    @Test
    fun stopCancelsAndClosesActiveGeneration() = runTest {
        val connection = FakeGatewayConnection()
        val repository = repository(remote(connection), storeWithCredential())
        repository.start(deployment)
        runCurrent()
        connection.emit(GatewayRepositoryFixtures.ready())
        runCurrent()

        repository.stop()

        assertTrue(connection.closed)
        assertEquals(ConnectionPhase.IDLE, repository.status.value.phase)
        assertNull(repository.snapshot.value)
    }

    @Test
    fun authenticationRejectionIsTerminalAndRemovesCredential() = runTest {
        val store = storeWithCredential()
        val unauthorized = DataException(
            AppError(AppErrorCode.UNAUTHORIZED, "expired", retryable = false),
        )
        val remote = FakeGatewayRemoteDataSource(listOf(Result.failure(unauthorized)))
        val repository = repository(remote, store)

        repository.start(deployment)
        runCurrent()

        assertEquals(ConnectionPhase.FAILED, repository.status.value.phase)
        assertEquals(ConnectionFailureReason.AUTHENTICATION_FAILED, repository.status.value.reason)
        assertEquals(listOf(deployment.endpoints.api), store.removedKeys)
    }

    @Test
    fun remoteLogoutClearsCredentialAndSnapshot() = runTest {
        val connection = FakeGatewayConnection()
        val store = storeWithCredential()
        val repository = repository(remote(connection), store)
        repository.start(deployment)
        runCurrent()
        connection.emit(GatewayRepositoryFixtures.ready())
        connection.emit(GatewayProtocolMessage.LoggedOut)
        runCurrent()

        assertEquals(ConnectionPhase.LOGGED_OUT, repository.status.value.phase)
        assertEquals(ConnectionFailureReason.SIGNED_OUT, repository.status.value.reason)
        assertNull(repository.snapshot.value)
        assertEquals(listOf(deployment.endpoints.api), store.removedKeys)
    }

    @Test
    fun malformedKnownPayloadEndsInTypedTerminalFailure() = runTest {
        val connection = FakeGatewayConnection()
        val repository = repository(remote(connection), storeWithCredential())
        repository.start(deployment)
        runCurrent()

        connection.emit(GatewayProtocolMessage.InvalidPayload("Ready"))
        runCurrent()

        assertEquals(ConnectionPhase.FAILED, repository.status.value.phase)
        assertEquals(ConnectionFailureReason.INVALID_PAYLOAD, repository.status.value.reason)
        assertNull(repository.snapshot.value)
    }

    @Test
    fun undecodableEventPayloadIsSkippedAndSessionSurvives() = runTest {
        val connection = FakeGatewayConnection()
        val repository = repository(remote(connection), storeWithCredential())
        repository.start(deployment)
        runCurrent()
        connection.emit(GatewayRepositoryFixtures.ready())
        runCurrent()
        assertEquals(ConnectionPhase.READY, repository.status.value.phase)

        connection.emit(GatewayProtocolMessage.InvalidPayload("UserVoiceStateUpdate"))
        runCurrent()

        assertEquals(ConnectionPhase.READY, repository.status.value.phase)
        assertNotNull(repository.snapshot.value)

        // Subsequent events are still processed normally.
        val event: GatewayEvent = GatewayEvent.TypingStarted("channel-1", "user-2")
        connection.emit(GatewayProtocolMessage.Event(event))
        runCurrent()
        assertEquals(setOf("user-2"), repository.snapshot.value?.typingUsers?.get("channel-1"))
    }

    @Test
    fun typingCommandsOnlyReachCurrentActiveConnection() = runTest {
        val first = FakeGatewayConnection()
        val second = FakeGatewayConnection()
        val repository = repository(
            FakeGatewayRemoteDataSource(listOf(Result.success(first), Result.success(second))),
            storeWithCredential(),
        )

        repository.setTyping("before-connect", true)
        repository.start(deployment)
        runCurrent()
        repository.setTyping("first-channel", true)
        repository.start(deployment)
        runCurrent()
        repository.setTyping("second-channel", false)

        assertEquals(listOf("first-channel" to true), first.typingCommands)
        assertEquals(listOf("second-channel" to false), second.typingCommands)
    }

    @Test
    fun cancellationWhileReadingCredentialIsNotMappedToAuthenticationFailure() = runTest {
        val store = FakeGatewaySessionStore().apply { readFailure = CancellationException("cancelled") }
        val repository = repository(FakeGatewayRemoteDataSource(emptyList()), store)

        repository.start(deployment)
        runCurrent()

        assertEquals(ConnectionPhase.CONNECTING, repository.status.value.phase)
        assertFalse(repository.status.value.reason == ConnectionFailureReason.AUTHENTICATION_FAILED)
    }

    private fun kotlinx.coroutines.test.TestScope.repository(
        remote: FakeGatewayRemoteDataSource,
        store: FakeGatewaySessionStore,
        sleep: suspend (Long) -> Unit = {},
    ): DefaultGatewayRepository = DefaultGatewayRepository(
        remoteDataSource = remote,
        sessionStore = store,
        reconnectPolicy = ReconnectPolicy(initialDelayMillis = 10, maximumDelayMillis = 40),
        scope = backgroundScope,
        sleep = sleep,
    )

    private fun remote(connection: GatewayConnection): FakeGatewayRemoteDataSource =
        FakeGatewayRemoteDataSource(listOf(Result.success(connection)))

    private fun storeWithCredential(): FakeGatewaySessionStore = FakeGatewaySessionStore(
        mutableMapOf(deployment.endpoints.api to credential),
    )
}

package com.rdxlabs.stonks.feature.notification.coordination

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionPhase
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionStatus
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayEvent
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationIntent
import com.rdxlabs.stonks.feature.notification.domain.repository.NotificationReceiptStore
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures
import com.rdxlabs.stonks.feature.notification.domain.usecase.EvaluateMessageNotificationUseCase
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelMute
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationCoordinatorTest {
    @Test
    fun ignoresEveryMessagingMutationExceptCreated() = runTest {
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val preferences = FakePreferencesRepository()
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, preferences, RecordingReceiptStore(), presenter)
        coordinator.start()

        gateway.emit(MessagingGatewayMutation.Deleted(NotificationFixtures.CHANNEL_ID, "message"))
        runCurrent()

        assertEquals(0, preferences.getCount)
        assertTrue(presenter.intents.isEmpty())
        coordinator.dispose()
    }

    @Test
    fun missingSnapshotProducesTypedEvaluationFailure() = runTest {
        val gateway = FakeGatewayRepository(null)
        val preferences = FakePreferencesRepository()
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, preferences, RecordingReceiptStore(), presenter)
        val failures = collectFailures(coordinator)
        coordinator.start()

        gateway.created()
        runCurrent()

        val failure = assertIs<NotificationCoordinatorFailure.ReceiptOrEvaluation>(failures.single())
        assertIs<NotificationReceiptOrEvaluationFailure.MissingSnapshot>(failure.failure)
        assertEquals(0, preferences.getCount)
        assertTrue(presenter.intents.isEmpty())
        coordinator.dispose()
    }

    @Test
    fun preferenceFailureIsReportedAndCollectionContinues() = runTest {
        val settingsError = error(AppErrorCode.STORAGE_FAILURE, "settings")
        var fail = true
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val preferences = FakePreferencesRepository {
            if (fail) OperationResult.Failure(settingsError) else OperationResult.Success(ClientPreferences())
        }
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, preferences, RecordingReceiptStore(), presenter)
        val failures = collectFailures(coordinator)
        coordinator.start()

        gateway.created()
        runCurrent()
        fail = false
        gateway.created("second")
        runCurrent()

        assertEquals(settingsError, assertIs<NotificationCoordinatorFailure.SettingsLoad>(failures.single()).error)
        assertEquals(listOf("second"), presenter.intents.map(NotificationIntent::messageId))
        coordinator.dispose()
    }

    @Test
    fun policySuppressionDoesNotPresent() = runTest {
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val preferences = FakePreferencesRepository {
            OperationResult.Success(
                ClientPreferences(notifications = NotificationPreferences(desktopNotifications = false)),
            )
        }
        val receipts = RecordingReceiptStore()
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, preferences, receipts, presenter)
        coordinator.start()

        gateway.created()
        runCurrent()

        assertTrue(receipts.claims.isEmpty())
        assertTrue(presenter.intents.isEmpty())
        coordinator.dispose()
    }

    @Test
    fun notifyDecisionUsesDeploymentArrivalTimeAndPresenter() = runTest {
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val receipts = RecordingReceiptStore()
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, FakePreferencesRepository(), receipts, presenter, now = 123_456L)
        coordinator.start()

        gateway.created()
        runCurrent()

        assertEquals(
            listOf(Receipt("https://chat.example/api", NotificationFixtures.CURRENT_USER_ID, "message")),
            receipts.claims
        )
        assertEquals(listOf("message"), presenter.intents.map(NotificationIntent::messageId))
        coordinator.dispose()
    }

    @Test
    fun clockIsCapturedAtArrivalBeforePreferencesLoad() = runTest {
        var now = 100L
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val preferences = FakePreferencesRepository {
            now = 200L
            OperationResult.Success(
                ClientPreferences(
                    notifications = NotificationPreferences(
                        channelMutes = mapOf(NotificationFixtures.CHANNEL_ID to ChannelMute(150L)),
                    ),
                ),
            )
        }
        val presenter = RecordingPresenter()
        val coordinator = coordinator(
            gateway,
            preferences,
            RecordingReceiptStore(),
            presenter,
            clock = NotificationClock { now },
        )
        coordinator.start()

        gateway.created()
        runCurrent()

        assertTrue(presenter.intents.isEmpty())
        coordinator.dispose()
    }

    @Test
    fun duplicateCreatedEventIsPresentedOnlyOnce() = runTest {
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, FakePreferencesRepository(), RecordingReceiptStore(), presenter)
        coordinator.start()

        gateway.created()
        gateway.created()
        runCurrent()

        assertEquals(1, presenter.intents.size)
        coordinator.dispose()
    }

    @Test
    fun receiptAndPresentationFailuresAreTypedAndDoNotCrashCollection() = runTest {
        val receiptError = error(AppErrorCode.STORAGE_FAILURE, "receipts")
        val presentationError = error(AppErrorCode.UNKNOWN, "presentation")
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val receipts = RecordingReceiptStore(failureForMessage = "message" to receiptError)
        val presenter = RecordingPresenter { OperationResult.Failure(presentationError) }
        val coordinator = coordinator(gateway, FakePreferencesRepository(), receipts, presenter)
        val failures = collectFailures(coordinator)
        coordinator.start()

        gateway.created()
        gateway.created("second")
        runCurrent()

        val evaluation = assertIs<NotificationCoordinatorFailure.ReceiptOrEvaluation>(failures[0])
        assertEquals(
            receiptError,
            assertIs<NotificationReceiptOrEvaluationFailure.OperationFailed>(evaluation.failure).error,
        )
        assertEquals(presentationError, assertIs<NotificationCoordinatorFailure.Presentation>(failures[1]).error)
        assertEquals(listOf("second"), presenter.intents.map(NotificationIntent::messageId))
        coordinator.dispose()
    }

    @Test
    fun startStopAndDisposeAreIdempotentAndNeverControlGateway() = runTest {
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, FakePreferencesRepository(), RecordingReceiptStore(), presenter)

        coordinator.start()
        coordinator.start()
        gateway.created("first")
        runCurrent()
        coordinator.stop()
        coordinator.stop()
        gateway.created("while-stopped")
        runCurrent()
        coordinator.start()
        gateway.created("second")
        runCurrent()
        coordinator.dispose()
        coordinator.dispose()
        coordinator.start()
        gateway.created("after-dispose")
        runCurrent()

        assertEquals(listOf("first", "second"), presenter.intents.map(NotificationIntent::messageId))
        assertEquals(0, gateway.startCount)
        assertEquals(0, gateway.stopCount)
        assertEquals(0, gateway.disposeCount)
    }

    @Test
    fun stoppingCancelsInFlightGenerationBeforeItCanPresent() = runTest {
        val releaseSettings = CompletableDeferred<Unit>()
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val preferences = FakePreferencesRepository {
            releaseSettings.await()
            OperationResult.Success(ClientPreferences())
        }
        val presenter = RecordingPresenter()
        val coordinator = coordinator(gateway, preferences, RecordingReceiptStore(), presenter)
        coordinator.start()
        gateway.created("stale")
        runCurrent()

        coordinator.stop()
        releaseSettings.complete(Unit)
        coordinator.start()
        gateway.created("current")
        runCurrent()

        assertEquals(listOf("current"), presenter.intents.map(NotificationIntent::messageId))
        coordinator.dispose()
    }

    @Test
    fun cancellationIsNotConvertedToFailureAndCoordinatorCanBeRestarted() = runTest {
        var cancelPresentation = true
        val gateway = FakeGatewayRepository(NotificationFixtures.snapshot())
        val presenter = RecordingPresenter {
            if (cancelPresentation) throw CancellationException("presenter cancelled")
            OperationResult.Success(Unit)
        }
        val coordinator = coordinator(gateway, FakePreferencesRepository(), RecordingReceiptStore(), presenter)
        val failures = collectFailures(coordinator)
        coordinator.start()

        gateway.created("cancelled")
        runCurrent()
        cancelPresentation = false
        coordinator.start()
        gateway.created("delivered")
        runCurrent()

        assertTrue(failures.isEmpty())
        assertEquals(listOf("cancelled", "delivered"), presenter.intents.map(NotificationIntent::messageId))
        coordinator.dispose()
    }

    private fun TestScope.coordinator(
        gateway: FakeGatewayRepository,
        preferences: ClientPreferencesRepository,
        receipts: NotificationReceiptStore,
        presenter: NotificationPresenter,
        now: Long = NotificationFixtures.NOW,
        clock: NotificationClock = NotificationClock { now },
    ): NotificationCoordinator = NotificationCoordinator(
        deploymentApiUrl = "https://chat.example/api",
        gatewayRepository = gateway,
        preferencesRepository = preferences,
        evaluateMessageNotification = EvaluateMessageNotificationUseCase(receipts),
        presenter = presenter,
        clock = clock,
        coroutineContext = UnconfinedTestDispatcher(testScheduler),
    )

    private fun TestScope.collectFailures(
        coordinator: NotificationCoordinator,
    ): MutableList<NotificationCoordinatorFailure> {
        val failures = mutableListOf<NotificationCoordinatorFailure>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { coordinator.failures.toList(failures) }
        return failures
    }

    private fun error(code: AppErrorCode, message: String): AppError = AppError(code, message, retryable = true)
}

private class FakeGatewayRepository(snapshot: GatewaySnapshot?) : GatewayRepository {
    private val mutableStatus = MutableStateFlow(ConnectionStatus(ConnectionPhase.IDLE))
    private val mutableSnapshot = MutableStateFlow(snapshot)
    private val mutableEvents = MutableSharedFlow<GatewayEvent>()
    private val mutableMessagingEvents = MutableSharedFlow<MessagingGatewayMutation>(extraBufferCapacity = 16)

    override val status: StateFlow<ConnectionStatus> = mutableStatus.asStateFlow()
    override val snapshot: StateFlow<GatewaySnapshot?> = mutableSnapshot.asStateFlow()
    override val events: SharedFlow<GatewayEvent> = mutableEvents.asSharedFlow()
    override val messagingEvents: SharedFlow<MessagingGatewayMutation> = mutableMessagingEvents.asSharedFlow()

    var startCount: Int = 0
    var stopCount: Int = 0
    var disposeCount: Int = 0

    suspend fun emit(mutation: MessagingGatewayMutation) {
        mutableMessagingEvents.emit(mutation)
    }

    suspend fun created(messageId: String = "message") {
        emit(MessagingGatewayMutation.Created(NotificationFixtures.message().copy(id = messageId)))
    }

    override suspend fun start(deployment: Deployment) {
        startCount += 1
    }

    override suspend fun stop() {
        stopCount += 1
    }

    override suspend fun setTyping(channelId: String, typing: Boolean) = Unit

    override suspend fun dispose() {
        disposeCount += 1
    }
}

private class FakePreferencesRepository(
    private val getResult: suspend () -> OperationResult<ClientPreferences> = {
        OperationResult.Success(ClientPreferences())
    },
) : ClientPreferencesRepository {
    var getCount: Int = 0

    override suspend fun get(): OperationResult<ClientPreferences> {
        getCount += 1
        return getResult()
    }

    override suspend fun replace(preferences: ClientPreferences): OperationResult<ClientPreferences> =
        OperationResult.Success(preferences)

    override suspend fun update(patch: ClientPreferencesPatch): OperationResult<ClientPreferences> =
        OperationResult.Success(patch.applyTo(ClientPreferences()))

    override suspend fun reset(): OperationResult<ClientPreferences> = OperationResult.Success(ClientPreferences())
}

private data class Receipt(val deploymentApiUrl: String, val userId: String, val messageId: String)

private class RecordingReceiptStore(
    private val failureForMessage: Pair<String, AppError>? = null,
) : NotificationReceiptStore {
    val claims = mutableListOf<Receipt>()
    private val claimed = mutableSetOf<Receipt>()

    override suspend fun claim(
        deploymentApiUrl: String,
        userId: String,
        messageId: String,
    ): OperationResult<Boolean> {
        if (failureForMessage?.first == messageId) return OperationResult.Failure(failureForMessage.second)
        val receipt = Receipt(deploymentApiUrl, userId, messageId)
        claims += receipt
        return OperationResult.Success(claimed.add(receipt))
    }

    override suspend fun clear(deploymentApiUrl: String, userId: String): OperationResult<Unit> =
        OperationResult.Success(Unit)
}

private class RecordingPresenter(
    private val result: suspend (NotificationIntent) -> OperationResult<Unit> = { OperationResult.Success(Unit) },
) : NotificationPresenter {
    val intents = mutableListOf<NotificationIntent>()

    override suspend fun present(intent: NotificationIntent): OperationResult<Unit> {
        intents += intent
        return result(intent)
    }
}

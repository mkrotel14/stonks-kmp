package com.rdxlabs.stonks.feature.notification.coordination

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationEvaluationInput
import com.rdxlabs.stonks.feature.notification.domain.usecase.EvaluateMessageNotificationUseCase
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.CoroutineContext


/** Coordinates gateway-created messages with the shared notification policy and a platform presenter. */
public class NotificationCoordinator(
    private val deploymentApiUrl: String,
    private val gatewayRepository: GatewayRepository,
    private val preferencesRepository: ClientPreferencesRepository,
    private val evaluateMessageNotification: EvaluateMessageNotificationUseCase,
    private val presenter: NotificationPresenter,
    private val clock: NotificationClock,
    coroutineContext: CoroutineContext = Dispatchers.Default,
) {
    private val lifecycleMutex = Mutex()
    private val supervisorJob = SupervisorJob()
    private val scope = CoroutineScope(supervisorJob + coroutineContext.minusKey(Job))
    private val mutableFailures = MutableSharedFlow<NotificationCoordinatorFailure>(extraBufferCapacity = 64)
    private var collectorJob: Job? = null
    private var generation: Long = 0
    private var disposed: Boolean = false

    public val failures: SharedFlow<NotificationCoordinatorFailure> = mutableFailures.asSharedFlow()

    init {
        require(deploymentApiUrl.isNotBlank()) { "deploymentApiUrl must not be blank" }
    }

    /** Starts notification collection without starting or otherwise changing the gateway lifecycle. */
    public suspend fun start() {
        val ready = lifecycleMutex.withLock {
            if (disposed || collectorJob?.isActive == true) return

            generation += 1
            val owner = generation
            val subscribed = CompletableDeferred<Unit>()
            val job = scope.launch {
                gatewayRepository.messagingEvents
                    .onSubscription { subscribed.complete(Unit) }
                    .collect { mutation ->
                        if (mutation is MessagingGatewayMutation.Created) {
                            process(owner, mutation.message)
                        }
                    }
            }
            job.invokeOnCompletion { subscribed.complete(Unit) }
            collectorJob = job
            subscribed
        }
        ready.await()
    }

    /** Stops collection for the current generation. Calling this repeatedly is safe. */
    public suspend fun stop() {
        val job = lifecycleMutex.withLock {
            val active = collectorJob ?: return
            generation += 1
            collectorJob = null
            active.cancel()
            active
        }
        job.join()
    }

    /** Permanently releases this coordinator. A disposed coordinator cannot be restarted. */
    public suspend fun dispose() {
        val jobs = lifecycleMutex.withLock {
            if (disposed) return
            disposed = true
            generation += 1
            val active = collectorJob
            collectorJob = null
            active?.cancel()
            supervisorJob.cancel()
            listOfNotNull(active)
        }
        jobs.joinAll()
    }

    private suspend fun process(owner: Long, message: Message) {
        val arrivalTime = try {
            clock.nowEpochMilliseconds()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            publishEvaluationFailure(owner, message.id, unexpectedEvaluationFailure())
            return
        }

        val snapshot = gatewayRepository.snapshot.value
        if (snapshot == null) {
            publishFailure(
                owner,
                NotificationCoordinatorFailure.ReceiptOrEvaluation(
                    message.id,
                    NotificationReceiptOrEvaluationFailure.MissingSnapshot,
                ),
            )
            return
        }

        val preferences = try {
            preferencesRepository.get()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            publishFailure(owner, NotificationCoordinatorFailure.SettingsLoad(message.id, unexpectedSettingsFailure()))
            return
        }
        val notificationPreferences = when (preferences) {
            is OperationResult.Failure -> {
                publishFailure(owner, NotificationCoordinatorFailure.SettingsLoad(message.id, preferences.error))
                return
            }

            is OperationResult.Success -> preferences.value.notifications
        }

        if (!isCurrent(owner)) return
        val evaluation = try {
            evaluateMessageNotification(
                deploymentApiUrl = deploymentApiUrl,
                input = NotificationEvaluationInput(
                    message = message,
                    snapshot = snapshot,
                    preferences = notificationPreferences,
                    nowEpochMilliseconds = arrivalTime,
                ),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            publishEvaluationFailure(owner, message.id, unexpectedEvaluationFailure())
            return
        }

        val decision = when (evaluation) {
            is OperationResult.Failure -> {
                publishEvaluationFailure(owner, message.id, evaluation.error)
                return
            }

            is OperationResult.Success -> evaluation.value
        }
        if (decision !is NotificationDecision.Notify || !isCurrent(owner)) return

        val presentation = try {
            presenter.present(decision.intent)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            publishFailure(
                owner,
                NotificationCoordinatorFailure.Presentation(message.id, unexpectedPresentationFailure()),
            )
            return
        }
        if (presentation is OperationResult.Failure) {
            publishFailure(owner, NotificationCoordinatorFailure.Presentation(message.id, presentation.error))
        }
    }

    private suspend fun publishEvaluationFailure(owner: Long, messageId: String, error: AppError) {
        publishFailure(
            owner,
            NotificationCoordinatorFailure.ReceiptOrEvaluation(
                messageId,
                NotificationReceiptOrEvaluationFailure.OperationFailed(error),
            ),
        )
    }

    private suspend fun publishFailure(owner: Long, failure: NotificationCoordinatorFailure) {
        if (isCurrent(owner)) mutableFailures.emit(failure)
    }

    private suspend fun isCurrent(owner: Long): Boolean = lifecycleMutex.withLock {
        !disposed && generation == owner && collectorJob?.isActive == true
    }

    private fun unexpectedSettingsFailure(): AppError = AppError(
        code = AppErrorCode.STORAGE_FAILURE,
        message = "Notification settings could not be loaded.",
        retryable = true,
    )

    private fun unexpectedEvaluationFailure(): AppError = AppError(
        code = AppErrorCode.UNKNOWN,
        message = "The notification could not be evaluated.",
        retryable = true,
    )

    private fun unexpectedPresentationFailure(): AppError = AppError(
        code = AppErrorCode.UNKNOWN,
        message = "The notification could not be presented.",
        retryable = true,
    )
}

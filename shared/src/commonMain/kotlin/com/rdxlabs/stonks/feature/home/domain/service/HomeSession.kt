package com.rdxlabs.stonks.feature.home.domain.service

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionFailureReason
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionPhase
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionStatus
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.home.domain.model.HomeSnapshotData
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

internal class HomeSession(
    private val deployment: Deployment,
    private val gateway: GatewayRepository,
    private val messaging: MessagingRepository,
    private val community: CommunityRepository,
    private val authentication: AuthenticationRepository,
) {
    internal data class State(val status: ConnectionStatus, val snapshot: HomeSnapshotData?, val stopped: Boolean)

    private val lifecycle = Mutex()
    private val stopped = MutableStateFlow(false)
    private var loggedOut = false

    val states: Flow<State> = combine(
        gateway.status,
        gateway.snapshot.map { it?.toHomeSnapshot() }.distinctUntilChanged(),
        stopped,
    ) { status, snapshot, isStopped ->
        val usableSnapshot = snapshot.takeUnless { isStopped || status.failure != null }
        State(status, usableSnapshot, isStopped)
    }.distinctUntilChanged()

    fun messageUpdates(channelId: String): Flow<Unit> = merge(
        gateway.messagingEvents.filter { it.channelId == channelId }.map { Unit },
        // A new Ready after a reconnect may cover messages missed while offline.
        gateway.status.drop(1).filter { it.phase == ConnectionPhase.READY }.map { Unit },
    ).filter { !stopped.value }

    suspend fun load(): OperationResult<HomeSnapshotData> {
        lifecycle.withLock {
            if (stopped.value) return OperationResult.Failure(signedOut)
            val status = gateway.status.value
            if (status.phase == ConnectionPhase.IDLE || status.failure?.retryable == true) {
                try {
                    gateway.start(deployment)
                } catch (_: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    return OperationResult.Failure(connectionUnavailable)
                } catch (_: Exception) {
                    return OperationResult.Failure(connectionUnavailable)
                }
            }
        }
        return withTimeoutOrNull(READY_TIMEOUT_MILLIS) {
            states.map { state ->
                val error = if (state.stopped) signedOut else state.status.failure
                when {
                    error != null -> OperationResult.Failure(error)
                    state.snapshot != null -> OperationResult.Success(state.snapshot)
                    else -> null
                }
            }.filterNotNull().first()
        } ?: OperationResult.Failure(
            AppError(AppErrorCode.NETWORK_UNAVAILABLE, "Still waiting to connect. Try again shortly.", retryable = true),
        )
    }

    suspend fun messages(channelId: String, beforeMessageId: String?): OperationResult<MessagePage> = activeOperation {
        messaging.fetchMessages(deployment, channelId, MessageQuery.History(beforeMessageId = beforeMessageId)).map {
            it.copy(messages = it.messages.sortedBy(Message::id))
        }
    }

    suspend fun send(channelId: String, content: String, idempotencyKey: String): OperationResult<Message> =
        activeOperation {
            messaging.sendMessage(deployment, SendMessageRequest(channelId, content, idempotencyKey = idempotencyKey))
        }

    suspend fun serverMemberCount(serverId: String): OperationResult<Int> = activeOperation {
        community.listMembers(deployment, serverId).map { it.entries.size }
    }

    suspend fun logout(): OperationResult<Unit> = lifecycle.withLock {
        if (loggedOut) return OperationResult.Success(Unit)
        stopGateway()
        authentication.logout(deployment).also { loggedOut = it is OperationResult.Success }
    }

    suspend fun close(): Unit = lifecycle.withLock { stopGateway() }

    private suspend fun stopGateway() {
        if (stopped.value) return
        stopped.value = true
        try {
            gateway.dispose()
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
        } catch (_: Exception) {
            // A socket teardown failure must not prevent local logout.
        }
    }

    private suspend fun <T> activeOperation(operation: suspend () -> OperationResult<T>): OperationResult<T> {
        val error = if (stopped.value) signedOut else gateway.status.value.failure?.takeIf { !it.retryable }
        if (error != null) return OperationResult.Failure(error)
        val result = operation()
        return if (stopped.value) OperationResult.Failure(signedOut) else result
    }
}

private const val READY_TIMEOUT_MILLIS = 15_000L
private val signedOut = AppError(AppErrorCode.UNAUTHORIZED, "Your session ended. Log in again.", retryable = false)
private val connectionUnavailable = AppError(
    AppErrorCode.NETWORK_UNAVAILABLE, "Could not connect to the server.", retryable = true,
)

private val ConnectionStatus.failure: AppError?
    get() = when (phase) {
        ConnectionPhase.LOGGED_OUT -> signedOut
        ConnectionPhase.FAILED -> when (reason) {
            ConnectionFailureReason.AUTHENTICATION_FAILED, ConnectionFailureReason.SIGNED_OUT -> signedOut
            ConnectionFailureReason.INVALID_PAYLOAD -> AppError(
                AppErrorCode.INCOMPATIBLE_SERVER, "The server returned an invalid home snapshot.", retryable = true,
            )
            else -> connectionUnavailable
        }
        else -> null
    }

private inline fun <T, R> OperationResult<T>.map(transform: (T) -> R): OperationResult<R> = when (this) {
    is OperationResult.Success -> OperationResult.Success(transform(value))
    is OperationResult.Failure -> this
}

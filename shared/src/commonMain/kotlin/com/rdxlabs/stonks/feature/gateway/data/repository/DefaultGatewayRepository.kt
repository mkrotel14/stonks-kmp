package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.data.mapper.GatewayModelMapper
import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolMessage
import com.rdxlabs.stonks.feature.gateway.data.source.GatewayConnection
import com.rdxlabs.stonks.feature.gateway.data.source.GatewayRemoteDataSource
import com.rdxlabs.stonks.feature.gateway.domain.model.*
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DefaultGatewayRepository(
    private val remoteDataSource: GatewayRemoteDataSource,
    private val sessionStore: SecureSessionStore,
    private val reconnectPolicy: ReconnectPolicy,
    private val scope: CoroutineScope,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
) : GatewayRepository {
    private val lifecycleMutex = Mutex()
    private val mutableStatus = MutableStateFlow(ConnectionStatus(ConnectionPhase.IDLE))
    private val mutableSnapshot = MutableStateFlow<GatewaySnapshot?>(null)
    private val mutableEvents = MutableSharedFlow<GatewayEvent>(extraBufferCapacity = 64)
    private val mutableMessagingEvents = MutableSharedFlow<MessagingGatewayMutation>(extraBufferCapacity = 64)
    private var generation: Long = 0
    private var connectionJob: Job? = null
    private var connection: GatewayConnection? = null

    override val status: StateFlow<ConnectionStatus> = mutableStatus.asStateFlow()
    override val snapshot: StateFlow<GatewaySnapshot?> = mutableSnapshot.asStateFlow()
    override val events: SharedFlow<GatewayEvent> = mutableEvents.asSharedFlow()
    override val messagingEvents: SharedFlow<MessagingGatewayMutation> = mutableMessagingEvents.asSharedFlow()

    override suspend fun start(deployment: Deployment) {
        lifecycleMutex.withLock {
            generation += 1
            connectionJob?.cancel()
            connection?.close()
            connection = null
            mutableSnapshot.value = null
            mutableStatus.value = ConnectionStatus(ConnectionPhase.CONNECTING, attempt = 1)
            val owner = generation
            connectionJob = scope.launch { connectionLoop(owner, deployment) }
        }
    }

    override suspend fun stop() {
        lifecycleMutex.withLock {
            generation += 1
            connectionJob?.cancel()
            connectionJob = null
            connection?.close()
            connection = null
            mutableSnapshot.value = null
            mutableStatus.value = ConnectionStatus(ConnectionPhase.IDLE)
        }
    }

    override suspend fun setTyping(channelId: String, typing: Boolean) {
        require(channelId.isNotBlank()) { "channelId must not be blank" }
        lifecycleMutex.withLock { connection }?.setTyping(channelId, typing)
    }

    override suspend fun dispose() {
        stop()
        scope.cancel()
    }

    private suspend fun connectionLoop(owner: Long, deployment: Deployment) {
        val credential = try {
            sessionStore.read(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            publishTerminal(owner, ConnectionFailureReason.AUTHENTICATION_FAILED)
            return
        }
        if (credential == null) {
            publishTerminal(owner, ConnectionFailureReason.AUTHENTICATION_FAILED)
            return
        }

        var attempt = 1
        while (isCurrent(owner)) {
            updateStatus(owner, if (attempt == 1) ConnectionPhase.CONNECTING else ConnectionPhase.RECONNECTING, attempt)
            try {
                val active = remoteDataSource.connect(deployment, credential.token)
                lifecycleMutex.withLock {
                    if (generation != owner) {
                        active.close()
                        return
                    }
                    connection = active
                }
                collect(owner, deployment, active)
                if (isCurrent(owner)) throw ConnectionClosedException()
            } catch (error: CancellationException) {
                throw error
            } catch (_: LoggedOutException) {
                return
            } catch (_: InvalidPayloadException) {
                return
            } catch (error: DataException) {
                if (error.error.code == AppErrorCode.UNAUTHORIZED) {
                    removeCredential(deployment)
                    publishTerminal(owner, ConnectionFailureReason.AUTHENTICATION_FAILED)
                    return
                }
            } catch (_: Throwable) {
                // A dropped socket is retryable while this generation remains current.
            } finally {
                lifecycleMutex.withLock {
                    if (generation == owner) connection = null
                }
            }

            if (!isCurrent(owner)) return
            updateStatus(owner, ConnectionPhase.RECONNECTING, attempt, ConnectionFailureReason.CONNECTION_LOST)
            sleep(reconnectPolicy.delayMillis(attempt))
            attempt += 1
        }
    }

    private suspend fun collect(owner: Long, deployment: Deployment, active: GatewayConnection) {
        active.messages.collect { message ->
            if (!isCurrent(owner)) return@collect
            when (message) {
                GatewayProtocolMessage.Authenticated -> updateStatus(owner, ConnectionPhase.AUTHENTICATED, 0)
                is GatewayProtocolMessage.Ready -> {
                    val currentUser = message.currentUser ?: return@collect
                    mutableSnapshot.value = GatewayModelMapper.snapshot(currentUser, message.payload)
                    updateStatus(owner, ConnectionPhase.READY, 0)
                }

                is GatewayProtocolMessage.Event -> {
                    mutableSnapshot.value = mutableSnapshot.value?.let { GatewayReducer.reduce(it, message.event) }
                    mutableEvents.emit(message.event)
                }

                is GatewayProtocolMessage.MessagingMutation -> mutableMessagingEvents.emit(message.mutation)

                is GatewayProtocolMessage.AuthenticationError -> throw DataException(
                    com.rdxlabs.stonks.core.error.AppError(
                        AppErrorCode.UNAUTHORIZED,
                        "The gateway session could not be authenticated.",
                        retryable = false,
                    ),
                )

                is GatewayProtocolMessage.InvalidPayload -> {
                    // A malformed Ready leaves the client without a usable
                    // snapshot and is terminal; any other undecodable event is
                    // skipped so one bad frame can never kill the session.
                    if (message.messageType == "Ready") {
                        publishTerminal(owner, ConnectionFailureReason.INVALID_PAYLOAD)
                        throw InvalidPayloadException()
                    }
                }

                GatewayProtocolMessage.LoggedOut -> {
                    mutableSnapshot.value = null
                    removeCredential(deployment)
                    updateStatus(owner, ConnectionPhase.LOGGED_OUT, 0, ConnectionFailureReason.SIGNED_OUT)
                    throw LoggedOutException()
                }

                GatewayProtocolMessage.Pong -> Unit
            }
        }
    }

    private suspend fun removeCredential(deployment: Deployment) {
        try {
            sessionStore.remove(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            // A storage cleanup failure must not hide the terminal gateway state.
        }
    }

    private suspend fun isCurrent(owner: Long): Boolean = lifecycleMutex.withLock { generation == owner }

    private suspend fun updateStatus(
        owner: Long,
        phase: ConnectionPhase,
        attempt: Int,
        reason: ConnectionFailureReason? = null,
    ) {
        if (isCurrent(owner)) mutableStatus.value = ConnectionStatus(phase, reason, attempt)
    }

    private suspend fun publishTerminal(owner: Long, reason: ConnectionFailureReason) {
        if (isCurrent(owner)) {
            mutableSnapshot.value = null
            mutableStatus.value = ConnectionStatus(ConnectionPhase.FAILED, reason)
        }
    }
}

private class LoggedOutException : Exception()
private class InvalidPayloadException : Exception()
private class ConnectionClosedException : Exception()

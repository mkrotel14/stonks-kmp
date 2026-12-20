package com.rdxlabs.stonks.feature.home.interop

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.data.repository.AppleSecureSessionStoreFactory
import com.rdxlabs.stonks.feature.authentication.data.repository.AuthenticationRepositoryFactory
import com.rdxlabs.stonks.feature.community.data.repository.CommunityRepositoryFactory
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.data.repository.GatewayRepositoryFactory
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionStatus
import com.rdxlabs.stonks.feature.home.domain.model.HomeSnapshotData
import com.rdxlabs.stonks.feature.home.domain.service.HomeSession
import com.rdxlabs.stonks.feature.messaging.data.repository.MessagingRepositoryFactory
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Swift-facing, non-generic adapter. No session credentials cross the framework boundary. */
public class IosHomeBridge(deployment: Deployment) {
    private val client = HttpClientFactory.create()
    private val session = AppleSecureSessionStoreFactory.create().let { store ->
        HomeSession(
            deployment,
            gateway = GatewayRepositoryFactory.create(store, client, advertiseMobile = true),
            messaging = MessagingRepositoryFactory.create(store, client),
            community = CommunityRepositoryFactory.create(store, client),
            authentication = AuthenticationRepositoryFactory.create(store, "Stonks iOS", client),
        )
    }
    private val lifetime = SupervisorJob()
    private val observers = CoroutineScope(lifetime + Dispatchers.Main)

    init {
        lifetime.invokeOnCompletion {
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    session.close()
                } finally {
                    client.close()
                }
            }
        }
    }

    public suspend fun load(): IosHomeLoadResult = withContext(Dispatchers.Default) {
        when (val result = session.load()) {
            is OperationResult.Success -> IosHomeLoadResult(result.value, null)
            is OperationResult.Failure -> IosHomeLoadResult(null, result.error)
        }
    }

    public suspend fun messages(channelId: String, beforeMessageId: String?): IosHomeHistoryResult =
        withContext(Dispatchers.Default) {
            when (val result = session.messages(channelId, beforeMessageId)) {
                is OperationResult.Success -> IosHomeHistoryResult(result.value, null)
                is OperationResult.Failure -> IosHomeHistoryResult(null, result.error)
            }
        }

    public suspend fun send(channelId: String, content: String, idempotencyKey: String): IosHomeSendResult =
        withContext(Dispatchers.Default) {
            when (val result = session.send(channelId, content, idempotencyKey)) {
                is OperationResult.Success -> IosHomeSendResult(result.value, null)
                is OperationResult.Failure -> IosHomeSendResult(null, result.error)
            }
        }

    public suspend fun serverMemberCount(serverId: String): IosHomeMemberCountResult =
        withContext(Dispatchers.Default) {
            when (val result = session.serverMemberCount(serverId)) {
                is OperationResult.Success -> IosHomeMemberCountResult(result.value, null)
                is OperationResult.Failure -> IosHomeMemberCountResult(0, result.error)
            }
        }

    public suspend fun logout(): AppError? = withContext(Dispatchers.Default) {
        when (val result = session.logout()) {
            is OperationResult.Success -> {
                close()
                null
            }

            is OperationResult.Failure -> result.error
        }
    }

    public fun observeHome(observer: IosHomeStateObserver): IosHomeObservation = observe(observer::didFinish) {
        session.states.collect { state -> observer.didUpdate(state.status, state.snapshot) }
    }

    public fun observeMessages(channelId: String, observer: IosHomeMessagesObserver): IosHomeObservation =
        observe(observer::didFinish) {
            session.messageUpdates(channelId).collect { observer.didInvalidate() }
        }

    public fun close(): Unit = lifetime.cancel()

    private fun observe(onEnd: () -> Unit, collect: suspend () -> Unit): IosHomeObservation {
        val job = observers.launch { collect() }
        job.invokeOnCompletion { onEnd() }
        return IosHomeObservation(job)
    }
}

public interface IosHomeStateObserver {
    public fun didUpdate(status: ConnectionStatus, snapshot: HomeSnapshotData?)
    public fun didFinish()
}

public interface IosHomeMessagesObserver {
    public fun didInvalidate()
    public fun didFinish()
}

public class IosHomeObservation internal constructor(private val job: Job) {
    public fun cancel(): Unit = job.cancel()
}

public class IosHomeLoadResult internal constructor(public val snapshot: HomeSnapshotData?, public val error: AppError?)
public class IosHomeHistoryResult internal constructor(public val page: MessagePage?, public val error: AppError?)
public class IosHomeSendResult internal constructor(public val message: Message?, public val error: AppError?)
public class IosHomeMemberCountResult internal constructor(public val count: Int, public val error: AppError?)

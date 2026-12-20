package com.rdxlabs.stonks.feature.home.domain.service

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.data.repository.AuthenticationRepositoryFactory
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.community.data.repository.CommunityRepositoryFactory
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.data.dto.CategoryDto
import com.rdxlabs.stonks.feature.gateway.data.dto.ChannelDto
import com.rdxlabs.stonks.feature.gateway.data.dto.ServerDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UnreadIdDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UnreadStateDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UserDto
import com.rdxlabs.stonks.feature.gateway.data.mapper.GatewayModelMapper
import com.rdxlabs.stonks.feature.gateway.data.repository.GatewayRepositoryFixtures
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionFailureReason
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionPhase
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionStatus
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayEvent
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayReducer
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.home.domain.model.HomeFriendData
import com.rdxlabs.stonks.feature.home.domain.model.HomeSnapshotData
import com.rdxlabs.stonks.feature.messaging.data.FakeMessagingSessionStore
import com.rdxlabs.stonks.feature.messaging.data.repository.MessagingRepositoryFactory
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSessionTest {
    @Test
    fun concurrentLoadsShareGatewayAndLiveUpdatesProjectTheLatestSnapshot() = runTest {
        withGraph { graph ->
            val first = async { graph.session.load() }
            val second = async { graph.session.load() }
            runCurrent()
            assertEquals(listOf(graph.deployment), graph.gateway.starts)
            assertFalse(first.isCompleted)

            val ready = readySnapshot()
            graph.gateway.ready(ready)
            val home = assertIs<OperationResult.Success<*>>(first.await()).value
            assertEquals(home, assertIs<OperationResult.Success<*>>(second.await()).value)
            assertEquals(home, assertIs<OperationResult.Success<*>>(graph.session.load()).value)
            val snapshot = graph.session.states.first { it.snapshot != null }.snapshot!!
            assertEquals("current-user", snapshot.currentUserId)
            assertEquals("alice", snapshot.currentUserName)
            assertEquals(listOf("dm", "group"), snapshot.directMessages.map { it.id })
            assertEquals(listOf("Bob", "Zeta"), snapshot.directMessages.map { it.name })
            assertEquals(1, snapshot.directMessages.first().mentionCount)
            assertEquals("last", snapshot.directMessages.first().lastMessageId)
            assertEquals(listOf("general", "voice"), snapshot.servers.single().channels.map { it.id })
            val (general, voice) = snapshot.servers.single().channels
            assertFalse(general.isVoice)
            assertTrue(general.supportsMessaging)
            assertTrue(voice.isVoice)
            assertFalse(voice.supportsMessaging)

            val observed = async { graph.session.states.filter { it.snapshot != null }.take(2).toList() }
            runCurrent()
            graph.gateway.snapshot.value = ready.copy(servers = ready.servers.mapValues { it.value.copy(name = "Renamed") })
            assertEquals(listOf("Stonks", "Renamed"), observed.await().map { it.snapshot?.servers?.single()?.name })
            assertEquals(1, graph.gateway.starts.size)
        }
    }

    @Test
    fun friendsOnlyLinkExistingDirectMessagesAndUpdateWhenOneArrives() = runTest {
        withGraph { graph ->
            val ready = readySnapshot()
            val bob = ready.users.getValue("bob").copy(relationship = "Friend")
            val ada = GatewayModelMapper.user(UserDto(id = "ada", username = "ada", relationship = "Friend"))
            val pending = ada.copy(id = "pending", username = "Pending", relationship = "Incoming")
            val group = ready.channels.getValue("group").copy(recipientIds = listOf(ready.currentUser.id, ada.id))
            val dm = ready.channels.getValue("dm")
            val unrelated = dm.copy(id = "unrelated", recipientIds = listOf(ada.id, pending.id))
            val initial = ready.copy(
                users = listOf(bob, ada, pending).associateBy { it.id },
                channels = ready.channels + (group.id to group) + (unrelated.id to unrelated),
            )
            graph.gateway.ready(initial)

            val expected = listOf(HomeFriendData("ada", "ada", null), HomeFriendData("bob", "Bob", "dm"))
            assertEquals(expected, assertIs<OperationResult.Success<HomeSnapshotData>>(graph.session.load()).value.friends)

            val observed = async { graph.session.states.filter { it.snapshot != null }.take(2).toList() }
            runCurrent()
            val newDm = dm.copy(id = "ada-dm", recipientIds = listOf(ada.id, ready.currentUser.id))
            graph.gateway.snapshot.value = GatewayReducer.reduce(initial, GatewayEvent.ChannelCreated(newDm))
            assertEquals(
                listOf(expected, listOf(expected.first().copy(conversationId = "ada-dm"), expected.last())),
                observed.await().map { it.snapshot?.friends },
            )
        }
    }

    @Test
    fun loadTimesOutWithoutRestartingAnActiveGatewayAndDoesNotRetryUnauthorized() = runTest {
        withGraph { graph ->
            val error = assertIs<OperationResult.Failure>(graph.session.load()).error
            assertEquals(AppErrorCode.NETWORK_UNAVAILABLE, error.code)
            assertTrue(error.retryable)
            assertEquals(1, graph.gateway.starts.size)

            val retry = async { graph.session.load() }
            runCurrent()
            assertEquals(1, graph.gateway.starts.size)
            graph.gateway.status.value = ConnectionStatus(ConnectionPhase.FAILED, ConnectionFailureReason.AUTHENTICATION_FAILED)
            assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(retry.await()).error.code)
            assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(graph.session.load()).error.code)
            assertEquals(1, graph.gateway.starts.size)
        }
    }

    @Test
    fun messageObservationInvalidatesOnlySelectedChannelAndAfterReconnect() = runTest {
        withGraph { graph ->
            graph.gateway.ready(readySnapshot())
            val updates = mutableListOf<Unit>()
            val observer = async { graph.session.messageUpdates("dm").take(2).toList(updates) }
            runCurrent()
            graph.gateway.messagingEvents.emit(MessagingGatewayMutation.Deleted("other", "id"))
            runCurrent()
            assertTrue(updates.isEmpty())
            graph.gateway.messagingEvents.emit(MessagingGatewayMutation.Deleted("dm", "id"))
            runCurrent()
            assertEquals(1, updates.size)
            graph.gateway.status.value = ConnectionStatus(ConnectionPhase.RECONNECTING)
            runCurrent()
            graph.gateway.ready(readySnapshot())
            assertEquals(2, observer.await().size)
        }
    }

    @Test
    fun historySendRefreshDirectoryAndLogoutReuseExistingAuthenticatedRoutes() = runTest {
        val channelId = "D".repeat(26)
        val serverId = "S".repeat(26)
        val cursor = "C".repeat(26)
        val historyPath = "/api/channels/$channelId/messages"
        val directoryPath = "/api/servers/$serverId/members"
        val requests = mutableListOf<String>()
        var sent = false
        val engine = MockEngine { request ->
            assertEquals("session-token", request.headers["x-session-token"])
            val path = request.url.encodedPath
            requests += "${request.method.value} $path"
            val response = when (path) {
                historyPath -> when (request.method) {
                    HttpMethod.Post -> {
                        assertEquals("send-key", request.headers["Idempotency-Key"])
                        sent = true
                        messageJson("new", channelId)
                    }
                    else -> if (sent) {
                        assertNull(request.url.parameters["before"])
                        "[${messageJson("new", channelId)},${messageJson("last", channelId)}]"
                    } else {
                        assertEquals(cursor, request.url.parameters["before"])
                        "[${messageJson("last", channelId)},${messageJson("first", channelId)}]"
                    }
                }
                directoryPath -> """{"users":[{"_id":"bob","username":"Bob"}],"members":[{"_id":{"server":"$serverId","user":"bob"}}]}"""
                "/api/auth/session/logout" -> return@MockEngine respond("", HttpStatusCode.BadGateway)
                else -> error("Unexpected request: $path")
            }
            respond(response, headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        withGraph(engine) { graph ->
            graph.gateway.ready(readySnapshot())
            val history = assertIs<OperationResult.Success<MessagePage>>(graph.session.messages(channelId, cursor))
            assertEquals(listOf("first", "last"), history.value.messages.map { it.id })
            val accepted = assertIs<OperationResult.Success<Message>>(graph.session.send(channelId, "hello", "send-key"))
            assertEquals("new", accepted.value.id)
            val refreshed = assertIs<OperationResult.Success<MessagePage>>(graph.session.messages(channelId, null))
            assertEquals(listOf("last", "new"), refreshed.value.messages.map { it.id })
            assertEquals(OperationResult.Success(1), graph.session.serverMemberCount(serverId))
            assertEquals(OperationResult.Success(Unit), graph.session.logout())
            assertEquals(1, graph.gateway.disposals)
            assertNull(graph.store.read(graph.deployment.endpoints.api))
            assertEquals("other-token", graph.store.read("https://other.example")?.token)
            assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(graph.session.load()).error.code)
            assertIs<OperationResult.Failure>(graph.session.messages(channelId, null))
            assertEquals(OperationResult.Success(Unit), graph.session.logout())
        }
        assertEquals(
            listOf(
                "GET $historyPath",
                "POST $historyPath",
                "GET $historyPath",
                "GET $directoryPath",
                "POST /api/auth/session/logout",
            ),
            requests,
        )
    }

    @Test
    fun failedKeychainRemovalCanBeRetriedButHomeCannotRestartAfterLogoutStarts() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.NoContent) }
        withGraph(engine) { graph ->
            graph.store.removeFailure = IllegalStateException("keychain unavailable")
            assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(graph.session.logout()).error.code)
            assertEquals(1, graph.gateway.disposals)
            assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(graph.session.load()).error.code)
            graph.store.removeFailure = null
            assertEquals(OperationResult.Success(Unit), graph.session.logout())
            assertEquals(1, graph.gateway.disposals)
            assertNull(graph.store.read(graph.deployment.endpoints.api))
        }
    }

    private inline fun withGraph(engine: MockEngine = MockEngine { error("Unexpected HTTP request") }, body: (TestGraph) -> Unit) {
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        }
        try {
            body(TestGraph(client))
        } finally {
            client.close()
            engine.close()
        }
    }

    private class TestGraph(client: HttpClient) {
        val deployment = GatewayRepositoryFixtures.deployment()
        val gateway = TestGateway()
        val store = FakeMessagingSessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("session-token", "session-id")
            credentials["https://other.example"] = SessionCredential("other-token", "other-id")
        }
        val session = HomeSession(
            deployment, gateway, MessagingRepositoryFactory.create(store, client), CommunityRepositoryFactory.create(store, client),
            AuthenticationRepositoryFactory.create(store, "Stonks Test", client),
        )
    }

    private class TestGateway : GatewayRepository {
        override val status = MutableStateFlow(ConnectionStatus(ConnectionPhase.IDLE))
        override val snapshot = MutableStateFlow<GatewaySnapshot?>(null)
        override val events = MutableSharedFlow<GatewayEvent>()
        override val messagingEvents = MutableSharedFlow<MessagingGatewayMutation>()
        val starts = mutableListOf<Deployment>()
        var disposals = 0

        override suspend fun start(deployment: Deployment) {
            starts += deployment
            status.value = ConnectionStatus(ConnectionPhase.CONNECTING)
        }

        fun ready(value: GatewaySnapshot) {
            snapshot.value = value
            status.value = ConnectionStatus(ConnectionPhase.READY)
        }

        override suspend fun setTyping(channelId: String, typing: Boolean) = Unit
        override suspend fun stop() {
            snapshot.value = null
            status.value = ConnectionStatus(ConnectionPhase.IDLE)
        }

        override suspend fun dispose() {
            disposals++
            stop()
        }
    }

    private fun readySnapshot(): GatewaySnapshot {
        val ready = GatewayRepositoryFixtures.ready()
        return GatewayModelMapper.snapshot(
            ready.currentUser!!,
            ready.payload.copy(
                users = listOf(UserDto(id = "bob", username = "bob", displayName = "Bob")),
                servers = listOf(
                    ServerDto("server", "Stonks", owner = "current-user", channels = listOf("voice", "general", "missing"),
                        categories = listOf(CategoryDto("cat", "Topics", listOf("general", "dm")))),
                ),
                channels = listOf(
                    ChannelDto("dm", "DirectMessage", recipients = listOf("current-user", "bob"), lastMessageId = "last"),
                    ChannelDto("group", "Group", name = "Zeta"),
                    ChannelDto("general", "TextChannel", name = "general", server = "server"),
                    ChannelDto("voice", "VoiceChannel", name = "voice", server = "server"),
                ),
                unreads = listOf(UnreadStateDto(UnreadIdDto("dm", "current-user"), mentions = listOf("ping"))),
            ),
        )
    }

    private fun messageJson(id: String, channelId: String): String =
        """{"_id":"$id","channel":"$channelId","author":"bob","content":"hello"}"""
}

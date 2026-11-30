package com.rdxlabs.stonks.feature.voice.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.voice.data.dto.VoiceJoinResponseDto
import com.rdxlabs.stonks.feature.voice.data.dto.VoiceNodeDto
import com.rdxlabs.stonks.feature.voice.data.source.VoiceRemoteDataSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefaultVoiceRepositoryTest {
    @Test
    fun joinUsesDeploymentKeyedTokenAndPrefersTheAdvertisedNode() = runTest {
        val deployment = deployment()
        val store = FakeVoiceSessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("token-one", "session")
            credentials["https://other.example/api"] = SessionCredential("wrong-token", "other")
        }
        val remote = FakeVoiceRemoteDataSource()
        val repository = DefaultVoiceRepository(remote, store)

        val result = assertIs<OperationResult.Success<*>>(
            repository.joinChannel(deployment, "channel1"),
        ).value.let { assertIs<com.rdxlabs.stonks.feature.voice.domain.model.VoiceJoinCredentials>(it) }

        assertEquals("channel1", result.channelId)
        assertEquals("livekit-token", result.token)
        assertEquals("wss://voice.example.com", result.serverUrl)
        assertEquals("node-one", remote.joinRequests.single().node)
        assertEquals(deployment.endpoints.api, remote.joinRequests.single().apiUrl)
        assertEquals("token-one", remote.joinRequests.single().token)
        assertEquals(listOf(deployment.endpoints.api), store.readKeys)
    }

    @Test
    fun joinWithoutNodesFallsBackToTheResponseUrlAndNormalizesTheScheme() = runTest {
        val deployment = deployment()
        val store = FakeVoiceSessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("token-one", "session")
        }
        val remote = FakeVoiceRemoteDataSource().apply {
            nodes = emptyList()
            joinResponse = VoiceJoinResponseDto(token = "t", url = "https://voice.example.com")
        }
        val repository = DefaultVoiceRepository(remote, store)

        val result = assertIs<OperationResult.Success<*>>(
            repository.joinChannel(deployment, "channel1"),
        ).value.let { assertIs<com.rdxlabs.stonks.feature.voice.domain.model.VoiceJoinCredentials>(it) }

        assertNull(remote.joinRequests.single().node)
        assertEquals("wss://voice.example.com", result.serverUrl)
    }

    @Test
    fun joinFailsWhenNeitherTheResponseNorTheNodeAdvertiseAnUrl() = runTest {
        val deployment = deployment()
        val store = FakeVoiceSessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("token-one", "session")
        }
        val remote = FakeVoiceRemoteDataSource().apply {
            nodes = listOf(VoiceNodeDto("node-one", null))
            joinResponse = VoiceJoinResponseDto(token = "t", url = null)
        }
        val repository = DefaultVoiceRepository(remote, store)

        val failure = assertIs<OperationResult.Failure>(repository.joinChannel(deployment, "channel1"))
        assertEquals(AppErrorCode.SERVER_FAILURE, failure.error.code)
    }

    @Test
    fun validationHappensBeforeCredentialOrRemoteAccess() = runTest {
        val deployment = deployment()
        val store = FakeVoiceSessionStore()
        val remote = FakeVoiceRemoteDataSource()
        val repository = DefaultVoiceRepository(remote, store)

        val failure = assertIs<OperationResult.Failure>(repository.joinChannel(deployment, " "))
        assertEquals(AppErrorCode.INVALID_INPUT, failure.error.code)
        assertTrue(store.readKeys.isEmpty())
        assertTrue(remote.joinRequests.isEmpty())
        assertEquals(0, remote.listNodesCalls)
    }

    @Test
    fun unauthorizedResponsesClearTheStoredSession() = runTest {
        val deployment = deployment()
        val store = FakeVoiceSessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("token-one", "session")
        }
        val remote = FakeVoiceRemoteDataSource().apply {
            joinFailure = DataException(AppError(AppErrorCode.UNAUTHORIZED, "denied", false))
        }
        val repository = DefaultVoiceRepository(remote, store)

        val failure = assertIs<OperationResult.Failure>(repository.joinChannel(deployment, "channel1"))
        assertEquals(AppErrorCode.UNAUTHORIZED, failure.error.code)
        assertEquals(listOf(deployment.endpoints.api), store.removedKeys)
    }

    @Test
    fun missingSessionFailsWithoutRemoteAccess() = runTest {
        val deployment = deployment()
        val store = FakeVoiceSessionStore()
        val remote = FakeVoiceRemoteDataSource()
        val repository = DefaultVoiceRepository(remote, store)

        val failure = assertIs<OperationResult.Failure>(repository.joinChannel(deployment, "channel1"))
        assertEquals(AppErrorCode.UNAUTHORIZED, failure.error.code)
        assertTrue(remote.joinRequests.isEmpty())
    }

    private fun deployment(api: String = "https://one.example/api") = Deployment(
        url = "https://one.example",
        displayName = "One",
        official = false,
        apiVersion = "0.8",
        capabilities = DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1_000_000),
        endpoints = DeploymentEndpoints(api, "wss://one.example", null, null, null, true),
    )
}

private class FakeVoiceRemoteDataSource : VoiceRemoteDataSource {
    data class JoinRequest(val apiUrl: String, val token: String, val channelId: String, val node: String?)

    var nodes: List<VoiceNodeDto> = listOf(VoiceNodeDto("node-one", "wss://voice.example.com"))
    var joinResponse: VoiceJoinResponseDto = VoiceJoinResponseDto("livekit-token", "wss://voice.example.com")
    var joinFailure: DataException? = null
    var listNodesCalls = 0
    val joinRequests = mutableListOf<JoinRequest>()

    override suspend fun listVoiceNodes(apiUrl: String): List<VoiceNodeDto> {
        listNodesCalls++
        return nodes
    }

    override suspend fun joinVoiceCall(
        apiUrl: String,
        token: String,
        channelId: String,
        node: String?,
    ): VoiceJoinResponseDto {
        joinRequests += JoinRequest(apiUrl, token, channelId, node)
        joinFailure?.let { throw it }
        return joinResponse
    }
}

private class FakeVoiceSessionStore : SecureSessionStore {
    val credentials = mutableMapOf<String, SessionCredential>()
    val readKeys = mutableListOf<String>()
    val removedKeys = mutableListOf<String>()

    override suspend fun read(deploymentKey: String): SessionCredential? {
        readKeys += deploymentKey
        return credentials[deploymentKey]
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        credentials[deploymentKey] = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removedKeys += deploymentKey
        credentials.remove(deploymentKey)
    }
}

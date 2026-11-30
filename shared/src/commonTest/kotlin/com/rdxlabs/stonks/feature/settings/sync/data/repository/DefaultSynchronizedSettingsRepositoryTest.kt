package com.rdxlabs.stonks.feature.settings.sync.data.repository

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
import com.rdxlabs.stonks.feature.settings.sync.data.dto.FetchSynchronizedSettingsRequestDto
import com.rdxlabs.stonks.feature.settings.sync.data.dto.SynchronizedSettingEntryDto
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.sync.data.model.SessionRejectionException
import com.rdxlabs.stonks.feature.settings.sync.data.source.SynchronizedSettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingsLimits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DefaultSynchronizedSettingsRepositoryTest {
    @Test
    fun fetchReturnsOpaqueEntriesAndRejectsUnrequestedKeys() = runTest {
        val remote = FakeSyncRemote().apply {
            fetched = mapOf("appearance" to SynchronizedSettingEntryDto(42, "{opaque}"))
        }
        val repository = DefaultSynchronizedSettingsRepository(remote, SyncSessionStore())
        val result = repository.fetch(deployment(), setOf("appearance"))
        val entry = assertIs<OperationResult.Success<*>>(result).value
            .let { it as Map<*, *> }["appearance"] as com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingEntry
        assertEquals(42, entry.timestamp)
        assertEquals("{opaque}", entry.value)

        remote.fetched = mapOf("other" to SynchronizedSettingEntryDto(1, "value"))
        assertEquals(AppErrorCode.SERVER_FAILURE, failure(repository.fetch(deployment(), setOf("appearance"))))
    }

    @Test
    fun keyCountAndLengthBoundsAreEnforced() = runTest {
        val repository = DefaultSynchronizedSettingsRepository(FakeSyncRemote(), SyncSessionStore())
        val tooMany = (0..SynchronizedSettingsLimits.MAX_KEYS_PER_REQUEST).associate { "key-$it" to "value" }

        assertEquals(AppErrorCode.INVALID_INPUT, failure(repository.set(deployment(), tooMany)))
        assertEquals(AppErrorCode.INVALID_INPUT, failure(repository.fetch(deployment(), setOf(""))))
        assertEquals(
            AppErrorCode.INVALID_INPUT,
            failure(repository.fetch(deployment(), setOf("x".repeat(SynchronizedSettingsLimits.MAX_KEY_LENGTH + 1)))),
        )
        assertIs<OperationResult.Success<Unit>>(
            repository.set(deployment(), mapOf("x".repeat(SynchronizedSettingsLimits.MAX_KEY_LENGTH) to "value")),
        )
    }

    @Test
    fun individualAndTotalValueBoundsAreEnforced() = runTest {
        val repository = DefaultSynchronizedSettingsRepository(FakeSyncRemote(), SyncSessionStore())
        assertEquals(
            AppErrorCode.INVALID_INPUT,
            failure(
                repository.set(
                    deployment(),
                    mapOf("key" to "x".repeat(SynchronizedSettingsLimits.MAX_VALUE_LENGTH + 1))
                )
            ),
        )
        val overTotal = mapOf(
            "one" to "x".repeat(SynchronizedSettingsLimits.MAX_VALUE_LENGTH),
            "two" to "x".repeat(SynchronizedSettingsLimits.MAX_VALUE_LENGTH),
            "three" to "x",
        )
        assertEquals(AppErrorCode.INVALID_INPUT, failure(repository.set(deployment(), overTotal)))
    }

    @Test
    fun setPreservesOpaqueValuesAndOptionalTimestamp() = runTest {
        val remote = FakeSyncRemote()
        val values = mapOf("appearance" to "{\"theme\":\"dark\"}")
        assertIs<OperationResult.Success<Unit>>(
            DefaultSynchronizedSettingsRepository(remote, SyncSessionStore()).set(deployment(), values, -5),
        )
        assertEquals(values, remote.setValues)
        assertEquals(-5, remote.timestamp)
    }

    @Test
    fun invalidSessionClearsCredentialPermissionDenialPreservesItAndCancellationPropagates() = runTest {
        val invalidStore = SyncSessionStore()
        val invalid = FakeSyncRemote().apply {
            failure = SessionRejectionException(
                SessionRejection.INVALID_SESSION,
                AppError(AppErrorCode.UNAUTHORIZED, "invalid session", false),
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultSynchronizedSettingsRepository(invalid, invalidStore).fetch(deployment(), emptySet())),
        )
        assertEquals(1, invalidStore.removeCalls)

        val deniedStore = SyncSessionStore()
        val denied = FakeSyncRemote().apply {
            failure = SessionRejectionException(
                SessionRejection.PERMISSION_DENIED,
                AppError(AppErrorCode.UNAUTHORIZED, "permission denied", false),
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultSynchronizedSettingsRepository(denied, deniedStore).fetch(deployment(), emptySet())),
        )
        assertEquals(0, deniedStore.removeCalls)
        assertEquals(SessionCredential("token", "session"), deniedStore.credential)

        val cancelling = FakeSyncRemote().apply { failure = CancellationException("cancel") }
        assertFailsWith<CancellationException> {
            DefaultSynchronizedSettingsRepository(cancelling, SyncSessionStore()).fetch(deployment(), emptySet())
        }
    }

    private fun failure(result: OperationResult<*>): AppErrorCode = assertIs<OperationResult.Failure>(result).error.code
}

private class FakeSyncRemote : SynchronizedSettingsRemoteDataSource {
    var fetched: Map<String, SynchronizedSettingEntryDto> = emptyMap()
    var setValues: Map<String, String>? = null
    var timestamp: Long? = null
    var failure: Throwable? = null

    override suspend fun fetch(
        apiUrl: String,
        token: String,
        request: FetchSynchronizedSettingsRequestDto
    ): Map<String, SynchronizedSettingEntryDto> {
        failure?.let { throw it }
        return fetched
    }

    override suspend fun set(apiUrl: String, token: String, values: Map<String, String>, timestamp: Long?) {
        failure?.let { throw it }
        setValues = values
        this.timestamp = timestamp
    }
}

private class SyncSessionStore : SecureSessionStore {
    var credential: SessionCredential? = SessionCredential("token", "session")
    var removeCalls: Int = 0
    override suspend fun read(deploymentKey: String): SessionCredential? = credential
    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        this.credential = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removeCalls++
        credential = null
    }
}

private fun deployment(): Deployment = Deployment(
    "https://chat.example",
    "Chat",
    false,
    "0.8",
    DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1_000_000),
    DeploymentEndpoints("https://chat.example/api", "wss://chat.example", null, null, null, false),
)

package com.rdxlabs.stonks.feature.settings.session.data.repository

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
import com.rdxlabs.stonks.feature.settings.session.data.dto.EditSessionRequestDto
import com.rdxlabs.stonks.feature.settings.session.data.dto.SessionInfoDto
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.session.data.model.SessionRejectionException
import com.rdxlabs.stonks.feature.settings.session.data.source.SessionSettingsRemoteDataSource
import com.rdxlabs.stonks.feature.settings.session.domain.model.MfaTicket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DefaultSessionSettingsRepositoryTest {
    @Test
    fun listAnnotatesOnlySecureStoreSessionAsCurrent() = runTest {
        val remote = FakeSessionRemote().apply {
            sessions = listOf(SessionInfoDto("other", "Laptop"), SessionInfoDto("current", "Phone"))
        }
        val repository = DefaultSessionSettingsRepository(remote, FakeSessionStore())

        val sessions = assertIs<OperationResult.Success<*>>(repository.list(deployment())).value
                as List<*>

        assertFalse((sessions[0] as com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession).isCurrent)
        assertTrue((sessions[1] as com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession).isCurrent)
    }

    @Test
    fun renameAllowsBackendSupportedNamesButRejectsBlankIdAndMismatchedBackendId() = runTest {
        val remote = FakeSessionRemote()
        val repository = DefaultSessionSettingsRepository(remote, FakeSessionStore())

        assertEquals(AppErrorCode.INVALID_INPUT, failure(repository.rename(deployment(), " ", "Name")))
        assertIs<OperationResult.Success<*>>(repository.rename(deployment(), "other", ""))

        remote.renamed = SessionInfoDto("different", "Renamed")
        assertEquals(AppErrorCode.SERVER_FAILURE, failure(repository.rename(deployment(), "other", "Renamed")))
    }

    @Test
    fun knownCurrentSessionCannotBeRevokedIndividually() = runTest {
        val remote = FakeSessionRemote()
        val repository = DefaultSessionSettingsRepository(remote, FakeSessionStore())

        assertEquals(
            AppErrorCode.INVALID_INPUT,
            failure(repository.revoke(deployment(), "current", MfaTicket("ticket")))
        )
        assertEquals(0, remote.revokeCalls)
    }

    @Test
    fun invalidMfaTicketDoesNotWipeValidCredentialForEitherRevokeOperation() = runTest {
        val store = FakeSessionStore()
        val rejection = SessionRejectionException(
            SessionRejection.MFA_AMBIGUOUS,
            AppError(AppErrorCode.UNAUTHORIZED, "invalid ticket", false),
        )
        val remote = FakeSessionRemote().apply {
            revokeFailure = rejection
            revokeAllFailure = rejection
        }
        val repository = DefaultSessionSettingsRepository(remote, store)

        assertEquals(AppErrorCode.UNAUTHORIZED, failure(repository.revoke(deployment(), "other", MfaTicket("bad"))))
        assertEquals(AppErrorCode.UNAUTHORIZED, failure(repository.revokeAll(deployment(), true, MfaTicket("bad"))))
        assertEquals(0, store.removeCalls)
        assertEquals(SessionCredential("token", "current"), store.credential)
    }

    @Test
    fun onlyDefinitiveNonMfaInvalidSessionRemovesCredential() = runTest {
        val invalidStore = FakeSessionStore()
        val invalidRemote = FakeSessionRemote().apply {
            listFailure = SessionRejectionException(
                SessionRejection.INVALID_SESSION,
                AppError(AppErrorCode.UNAUTHORIZED, "invalid session", false),
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultSessionSettingsRepository(invalidRemote, invalidStore).list(deployment())),
        )
        assertEquals(1, invalidStore.removeCalls)

        val deniedStore = FakeSessionStore()
        val deniedRemote = FakeSessionRemote().apply {
            listFailure = SessionRejectionException(
                SessionRejection.PERMISSION_DENIED,
                AppError(AppErrorCode.UNAUTHORIZED, "permission denied", false),
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultSessionSettingsRepository(deniedRemote, deniedStore).list(deployment())),
        )
        assertEquals(0, deniedStore.removeCalls)
        assertEquals(SessionCredential("token", "current"), deniedStore.credential)
    }

    @Test
    fun successfulRevokeAllRemovesCredentialOnlyWhenSelfIsIncluded() = runTest {
        val keepStore = FakeSessionStore()
        DefaultSessionSettingsRepository(FakeSessionRemote(), keepStore)
            .revokeAll(deployment(), false, MfaTicket("ticket"))
        assertEquals(0, keepStore.removeCalls)

        val removeStore = FakeSessionStore()
        val result = DefaultSessionSettingsRepository(FakeSessionRemote(), removeStore)
            .revokeAll(deployment(), true, MfaTicket("ticket"))
        assertIs<OperationResult.Success<Unit>>(result)
        assertEquals(1, removeStore.removeCalls)
        assertEquals(null, removeStore.credential)
    }

    @Test
    fun cancellationIsNeverConvertedToFailure() = runTest {
        val remote = FakeSessionRemote().apply { listFailure = CancellationException("cancel") }
        assertFailsWith<CancellationException> {
            DefaultSessionSettingsRepository(remote, FakeSessionStore()).list(deployment())
        }
    }

    private fun failure(result: OperationResult<*>): AppErrorCode = assertIs<OperationResult.Failure>(result).error.code
}

private class FakeSessionStore : SecureSessionStore {
    var credential: SessionCredential? = SessionCredential("token", "current")
    var removeCalls: Int = 0

    override suspend fun read(deploymentKey: String): SessionCredential? = credential
    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        this.credential = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removeCalls++; credential = null
    }
}

private class FakeSessionRemote : SessionSettingsRemoteDataSource {
    var sessions: List<SessionInfoDto> = emptyList()
    var renamed: SessionInfoDto = SessionInfoDto("other", "Renamed")
    var revokeCalls: Int = 0
    var listFailure: Throwable? = null
    var revokeFailure: Throwable? = null
    var revokeAllFailure: Throwable? = null

    override suspend fun list(apiUrl: String, token: String): List<SessionInfoDto> {
        listFailure?.let { throw it }
        return sessions
    }

    override suspend fun rename(
        apiUrl: String,
        token: String,
        sessionId: String,
        request: EditSessionRequestDto
    ): SessionInfoDto = renamed

    override suspend fun revoke(apiUrl: String, token: String, sessionId: String, mfaTicket: String) {
        revokeCalls++
        revokeFailure?.let { throw it }
    }

    override suspend fun revokeAll(apiUrl: String, token: String, revokeSelf: Boolean, mfaTicket: String) {
        revokeAllFailure?.let { throw it }
    }
}

private fun deployment(): Deployment = Deployment(
    url = "https://chat.example",
    displayName = "Chat",
    official = false,
    apiVersion = "0.8",
    capabilities = DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1_000_000),
    endpoints = DeploymentEndpoints("https://chat.example/api", "wss://chat.example", null, null, null, false),
)

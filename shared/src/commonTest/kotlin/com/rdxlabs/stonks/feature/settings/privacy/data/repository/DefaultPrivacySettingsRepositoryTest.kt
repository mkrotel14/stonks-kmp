package com.rdxlabs.stonks.feature.settings.privacy.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.settings.privacy.data.dto.PrivacyUserDto
import com.rdxlabs.stonks.feature.settings.privacy.data.dto.RelationshipDto
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejectionException
import com.rdxlabs.stonks.feature.settings.privacy.data.source.PrivacySettingsRemoteDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DefaultPrivacySettingsRepositoryTest {
    @Test
    fun listUsesOnlyBlockedRelationsDeduplicatesAndFetchesEachUser() = runTest {
        val remote = FakePrivacyRemote().apply {
            current = PrivacyUserDto(
                "self",
                "self",
                relations = listOf(
                    RelationshipDto("blocked", "Blocked"),
                    RelationshipDto("friend", "Friend"),
                    RelationshipDto("blocked", "Blocked"),
                ),
            )
            users["blocked"] = PrivacyUserDto("blocked", "ada", "Ada")
        }
        val result = DefaultPrivacySettingsRepository(remote, PrivacySessionStore()).listBlockedUsers(deployment())
        val users = assertIs<OperationResult.Success<*>>(result).value as List<*>

        assertEquals(listOf("blocked"), remote.fetchedIds)
        assertEquals(
            "Ada",
            (users.single() as com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser).displayName
        )
    }

    @Test
    fun listAndUnblockVerifyReturnedUserId() = runTest {
        val listRemote = FakePrivacyRemote().apply {
            current = PrivacyUserDto("self", "self", relations = listOf(RelationshipDto("expected", "Blocked")))
            users["expected"] = PrivacyUserDto("wrong", "user")
        }
        assertEquals(
            AppErrorCode.SERVER_FAILURE,
            failure(DefaultPrivacySettingsRepository(listRemote, PrivacySessionStore()).listBlockedUsers(deployment())),
        )

        val unblockRemote = FakePrivacyRemote().apply { unblocked = PrivacyUserDto("wrong", "user") }
        assertEquals(
            AppErrorCode.SERVER_FAILURE,
            failure(
                DefaultPrivacySettingsRepository(unblockRemote, PrivacySessionStore()).unblockUser(
                    deployment(),
                    "expected"
                )
            ),
        )
    }

    @Test
    fun unblockReturnsTypedUserAndRejectsBlankId() = runTest {
        val remote = FakePrivacyRemote().apply { unblocked = PrivacyUserDto("user", "ada", "Ada") }
        val repository = DefaultPrivacySettingsRepository(remote, PrivacySessionStore())

        assertEquals(AppErrorCode.INVALID_INPUT, failure(repository.unblockUser(deployment(), " ")))
        val user = assertIs<OperationResult.Success<*>>(repository.unblockUser(deployment(), "user")).value
                as com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser
        assertEquals("ada", user.username)
    }

    @Test
    fun invalidSessionRemovesCredentialButPermissionDenialPreservesIt() = runTest {
        val invalidStore = PrivacySessionStore()
        val invalidRemote = FakePrivacyRemote().apply {
            currentFailure = SessionRejectionException(
                SessionRejection.INVALID_SESSION,
                AppError(AppErrorCode.UNAUTHORIZED, "invalid session", false),
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultPrivacySettingsRepository(invalidRemote, invalidStore).listBlockedUsers(deployment())),
        )
        assertEquals(1, invalidStore.removeCalls)

        val deniedStore = PrivacySessionStore()
        val deniedRemote = FakePrivacyRemote().apply {
            currentFailure = SessionRejectionException(
                SessionRejection.PERMISSION_DENIED,
                AppError(AppErrorCode.UNAUTHORIZED, "permission denied", false),
            )
        }
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            failure(DefaultPrivacySettingsRepository(deniedRemote, deniedStore).listBlockedUsers(deployment())),
        )
        assertEquals(0, deniedStore.removeCalls)
        assertEquals(SessionCredential("token", "session"), deniedStore.credential)
    }

    @Test
    fun cancellationPropagates() = runTest {
        val remote = FakePrivacyRemote().apply { currentFailure = CancellationException("cancel") }
        assertFailsWith<CancellationException> {
            DefaultPrivacySettingsRepository(remote, PrivacySessionStore()).listBlockedUsers(deployment())
        }
    }

    private fun failure(result: OperationResult<*>): AppErrorCode = assertIs<OperationResult.Failure>(result).error.code
}

private class FakePrivacyRemote : PrivacySettingsRemoteDataSource {
    var current: PrivacyUserDto = PrivacyUserDto("self", "self")
    val users: MutableMap<String, PrivacyUserDto> = mutableMapOf()
    val fetchedIds: MutableList<String> = mutableListOf()
    var unblocked: PrivacyUserDto = PrivacyUserDto("user", "user")
    var currentFailure: Throwable? = null

    override suspend fun fetchCurrentUser(apiUrl: String, token: String): PrivacyUserDto {
        currentFailure?.let { throw it }
        return current
    }

    override suspend fun fetchUser(apiUrl: String, token: String, userId: String): PrivacyUserDto {
        fetchedIds += userId
        return users.getValue(userId)
    }

    override suspend fun unblockUser(apiUrl: String, token: String, userId: String): PrivacyUserDto = unblocked
}

private class PrivacySessionStore : SecureSessionStore {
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

package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.community.data.dto.CreatedRoleDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberDirectoryDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberIdDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DefaultCommunityRepositoryFailureTest {
    private val f = CommunityRepositoryFixtures

    @Test
    fun missingCredentialReturnsUnauthorizedWithoutCallingRemote() = runTest {
        val remote = FakeCommunityRemoteDataSource()
        val result = DefaultCommunityRepository(remote, FakeCommunitySessionStore())
            .deleteChannel(f.deployment(), f.CHANNEL_ID)

        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(result).error.code)
        assertTrue(remote.calls.isEmpty())
    }

    @Test
    fun unauthorizedRemoteFailureRemovesOnlyCurrentDeploymentCredential() = runTest {
        val deployment = f.deployment()
        val otherKey = "https://other.example/api"
        val store = FakeCommunitySessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("expired", "one")
            credentials[otherKey] = SessionCredential("still-valid", "two")
        }
        val remote = FakeCommunityRemoteDataSource().apply {
            failure = DataException(AppError(AppErrorCode.UNAUTHORIZED, "expired", false))
        }

        val result = DefaultCommunityRepository(remote, store).deleteChannel(deployment, f.CHANNEL_ID)

        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(result).error.code)
        assertEquals(listOf(deployment.endpoints.api), store.removedKeys)
        assertEquals("still-valid", store.credentials[otherKey]?.token)
    }

    @Test
    fun secureStorageReadAndCleanupFailuresAreReported() = runTest {
        val deployment = f.deployment()
        val readStore = FakeCommunitySessionStore().apply { readFailure = IllegalStateException("disk") }
        val readResult = DefaultCommunityRepository(FakeCommunityRemoteDataSource(), readStore)
            .deleteChannel(deployment, f.CHANNEL_ID)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(readResult).error.code)

        val removeStore = FakeCommunitySessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("expired", "one")
            removeFailure = IllegalStateException("disk")
        }
        val remote = FakeCommunityRemoteDataSource().apply {
            failure = DataException(AppError(AppErrorCode.UNAUTHORIZED, "expired", false))
        }
        val removeResult = DefaultCommunityRepository(remote, removeStore).deleteChannel(deployment, f.CHANNEL_ID)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(removeResult).error.code)
    }

    @Test
    fun cancellationFromStorageRemoteAndCredentialCleanupPropagates() = runTest {
        val deployment = f.deployment()
        val readStore = FakeCommunitySessionStore().apply { readFailure = CancellationException("read") }
        assertFailsWith<CancellationException> {
            DefaultCommunityRepository(FakeCommunityRemoteDataSource(), readStore).deleteChannel(
                deployment,
                f.CHANNEL_ID
            )
        }

        val remoteStore = authenticatedStore(deployment.endpoints.api)
        val cancellingRemote = FakeCommunityRemoteDataSource().apply { failure = CancellationException("remote") }
        assertFailsWith<CancellationException> {
            DefaultCommunityRepository(cancellingRemote, remoteStore).deleteChannel(deployment, f.CHANNEL_ID)
        }

        val removeStore =
            authenticatedStore(deployment.endpoints.api).apply { removeFailure = CancellationException("remove") }
        val unauthorizedRemote = FakeCommunityRemoteDataSource().apply {
            failure = DataException(AppError(AppErrorCode.UNAUTHORIZED, "expired", false))
        }
        assertFailsWith<CancellationException> {
            DefaultCommunityRepository(unauthorizedRemote, removeStore).deleteChannel(deployment, f.CHANNEL_ID)
        }
    }

    @Test
    fun invalidMapperResponsesBecomeNonRetryableServerFailures() = runTest {
        val deployment = f.deployment()
        val store = authenticatedStore(deployment.endpoints.api)
        val invalidRole = FakeCommunityRemoteDataSource().apply { createdRole = CreatedRoleDto() }
        val roleResult =
            DefaultCommunityRepository(invalidRole, store).createRole(deployment, f.SERVER_ID, f.roleCreate)
        assertInvalidResponse(roleResult)

        val invalidDirectory = FakeCommunityRemoteDataSource().apply {
            directory = MemberDirectoryDto(members = listOf(MemberDto(MemberIdDto(f.SERVER_ID, "missing"))))
        }
        val directoryResult = DefaultCommunityRepository(invalidDirectory, store).listMembers(deployment, f.SERVER_ID)
        assertInvalidResponse(directoryResult)
    }

    private fun authenticatedStore(key: String) = FakeCommunitySessionStore().apply {
        credentials[key] = SessionCredential("token", "session")
    }

    private fun assertInvalidResponse(result: OperationResult<*>) {
        val error = assertIs<OperationResult.Failure>(result).error
        assertEquals(AppErrorCode.SERVER_FAILURE, error.code)
        assertEquals(false, error.retryable)
    }
}

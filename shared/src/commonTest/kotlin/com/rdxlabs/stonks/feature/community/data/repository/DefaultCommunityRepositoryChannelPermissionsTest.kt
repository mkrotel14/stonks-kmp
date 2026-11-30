package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DefaultCommunityRepositoryChannelPermissionsTest {
    private val f = CommunityRepositoryFixtures

    @Test
    fun channelPermissionSettersRouteWithDeploymentKeyedToken() = runTest {
        val deployment = f.deployment()
        val store = FakeCommunitySessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("token-one", "session")
        }
        val remote = FakeCommunityRemoteDataSource()
        val repository = DefaultCommunityRepository(remote, store)

        val roleResult = repository.setChannelRolePermissions(
            deployment,
            f.CHANNEL_ID,
            SetRolePermissionsRequest(f.ROLE_ID, PermissionOverride(allow = 5, deny = 2)),
        )
        assertIs<OperationResult.Success<*>>(roleResult)
        assertEquals(5, remote.permissionRequest?.permissions?.allow)
        assertEquals(2, remote.permissionRequest?.permissions?.deny)

        val defaultResult = repository.setChannelDefaultPermissions(deployment, f.CHANNEL_ID, PermissionOverride(7, 3))
        assertIs<OperationResult.Success<*>>(defaultResult)
        assertEquals(7, remote.permissionRequest?.permissions?.allow)
        assertEquals(3, remote.permissionRequest?.permissions?.deny)

        assertEquals(
            listOf("setChannelRolePermissions", "setChannelDefaultPermissions"),
            remote.calls.map { it.operation },
        )
        assertTrue(remote.calls.all { it.apiUrl == deployment.endpoints.api && it.token == "token-one" })
        assertEquals(f.CHANNEL_ID, remote.calls[0].ids[0])
        assertEquals(f.ROLE_ID, remote.calls[0].ids[1])
        assertEquals(f.CHANNEL_ID, remote.calls[1].ids[0])
    }

    @Test
    fun validationHappensBeforeCredentialOrRemoteAccess() = runTest {
        val deployment = f.deployment()
        val store = FakeCommunitySessionStore()
        val remote = FakeCommunityRemoteDataSource()
        val repository = DefaultCommunityRepository(remote, store)

        val invalidCalls: List<suspend () -> OperationResult<*>> = listOf(
            {
                repository.setChannelRolePermissions(
                    deployment,
                    "!",
                    SetRolePermissionsRequest(f.ROLE_ID, PermissionOverride(1, 0)),
                )
            },
            {
                repository.setChannelRolePermissions(
                    deployment,
                    f.CHANNEL_ID,
                    SetRolePermissionsRequest("!", PermissionOverride(1, 0)),
                )
            },
            { repository.setChannelDefaultPermissions(deployment, "!", PermissionOverride(1, 0)) },
        )
        invalidCalls.forEach { call ->
            assertEquals(
                AppErrorCode.INVALID_INPUT,
                assertIs<OperationResult.Failure>(call()).error.code,
            )
        }
        assertTrue(store.readKeys.isEmpty())
        assertTrue(remote.calls.isEmpty())
    }
}

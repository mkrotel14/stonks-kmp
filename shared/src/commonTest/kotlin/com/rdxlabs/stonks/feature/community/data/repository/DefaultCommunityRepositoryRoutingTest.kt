package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.community.domain.model.*
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DefaultCommunityRepositoryRoutingTest {
    private val f = CommunityRepositoryFixtures

    @Test
    fun everyOperationUsesDeploymentKeyedTokenRoutesAndMaps() = runTest {
        val deployment = f.deployment()
        val store = FakeCommunitySessionStore().apply {
            credentials[deployment.endpoints.api] = SessionCredential("token-one", "session")
            credentials["https://other.example/api"] = SessionCredential("wrong-token", "other")
        }
        val remote = FakeCommunityRemoteDataSource()
        val repository = DefaultCommunityRepository(remote, store)

        assertEquals(
            f.SERVER_ID,
            assertIs<OperationResult.Success<*>>(
                repository.updateServer(
                    deployment,
                    f.SERVER_ID,
                    f.serverUpdate
                )
            ).value.let { assertIs<com.rdxlabs.stonks.feature.gateway.domain.model.Server>(it).id })
        assertEquals(
            f.CHANNEL_ID,
            assertIs<OperationResult.Success<*>>(
                repository.createChannel(
                    deployment,
                    f.SERVER_ID,
                    f.channelCreate
                )
            ).value.let { assertIs<com.rdxlabs.stonks.feature.gateway.domain.model.Channel>(it).id })
        assertIs<OperationResult.Success<*>>(repository.updateChannel(deployment, f.CHANNEL_ID, f.channelUpdate))
        assertIs<OperationResult.Success<Unit>>(repository.deleteChannel(deployment, f.CHANNEL_ID))
        assertIs<OperationResult.Success<*>>(
            repository.replaceCategories(
                deployment,
                f.SERVER_ID,
                f.categoryReplacement
            )
        )
        assertEquals(
            f.ROLE_ID,
            assertIs<OperationResult.Success<RoleCreationResult>>(
                repository.createRole(
                    deployment,
                    f.SERVER_ID,
                    f.roleCreate
                )
            ).value.roleId
        )
        assertEquals(
            f.ROLE_ID,
            assertIs<OperationResult.Success<com.rdxlabs.stonks.feature.gateway.domain.model.Role>>(
                repository.updateRole(
                    deployment,
                    f.SERVER_ID,
                    f.ROLE_ID,
                    f.roleUpdate
                )
            ).value.id
        )
        assertIs<OperationResult.Success<Unit>>(repository.deleteRole(deployment, f.SERVER_ID, f.ROLE_ID))
        assertIs<OperationResult.Success<*>>(repository.setRolePermissions(deployment, f.SERVER_ID, f.rolePermissions))
        assertIs<OperationResult.Success<*>>(
            repository.setDefaultPermissions(
                deployment,
                f.SERVER_ID,
                f.defaultPermissions
            )
        )
        assertEquals(
            f.USER_ID,
            assertIs<OperationResult.Success<MemberDirectory>>(
                repository.listMembers(
                    deployment,
                    f.SERVER_ID,
                    true
                )
            ).value.entries.single().user.id
        )
        assertIs<OperationResult.Success<Unit>>(repository.editMember(deployment, f.SERVER_ID, f.USER_ID, f.memberEdit))
        assertIs<OperationResult.Success<Unit>>(repository.kickMember(deployment, f.SERVER_ID, f.USER_ID))
        assertIs<OperationResult.Success<Unit>>(repository.banMember(deployment, f.SERVER_ID, f.USER_ID, f.ban))
        assertEquals(
            f.CODE,
            assertIs<OperationResult.Success<ResolvedInvite>>(repository.resolveInvite(deployment, f.CODE)).value.code
        )
        assertIs<OperationResult.Success<InviteJoinResult.ServerCommunity>>(repository.joinInvite(deployment, f.CODE))
        assertEquals(
            f.CODE,
            assertIs<OperationResult.Success<CommunityInvite>>(
                repository.createInvite(
                    deployment,
                    f.CHANNEL_ID,
                    f.createInvite
                )
            ).value.code
        )
        assertEquals(
            f.CODE,
            assertIs<OperationResult.Success<List<CommunityInvite>>>(
                repository.listInvites(
                    deployment,
                    f.SERVER_ID
                )
            ).value.single().code
        )
        assertIs<OperationResult.Success<Unit>>(repository.revokeInvite(deployment, f.CODE))

        assertEquals(
            listOf(
                "updateServer",
                "createChannel",
                "updateChannel",
                "deleteChannel",
                "updateServer",
                "createRole",
                "updateRole",
                "deleteRole",
                "setRolePermissions",
                "setDefaultPermissions",
                "listMembers:true",
                "editMember",
                "kickMember",
                "banMember",
                "resolveInvite",
                "joinInvite",
                "createInvite",
                "listInvites",
                "revokeInvite"
            ),
            remote.calls.map { it.operation },
        )
        assertTrue(remote.calls.all { it.apiUrl == deployment.endpoints.api && it.token == "token-one" })
        assertTrue(store.readKeys.all { it == deployment.endpoints.api })

        assertEquals("Renamed", remote.updateServerRequests.first().name)
        assertEquals(listOf("Description"), remote.updateServerRequests.first().remove)
        assertEquals("category1", remote.updateServerRequests.last().categories?.single()?.id)
        assertEquals("Text", remote.createChannelRequest?.type)
        assertEquals("news", remote.updateChannelRequest?.name)
        assertEquals(listOf("Description"), remote.updateChannelRequest?.remove)
        assertEquals("Helpers", remote.updateRoleRequest?.name)
        assertEquals(listOf("Icon"), remote.updateRoleRequest?.remove)
        assertEquals(3, remote.permissionRequest?.permissions?.allow)
        assertEquals(4, remote.permissionRequest?.permissions?.deny)
        assertEquals(9, remote.defaultPermissionRequest?.permissions)
        assertEquals("Alice", remote.memberRequest?.nickname)
        assertEquals(listOf("Pronouns"), remote.memberRequest?.remove)
        assertEquals(false, remote.memberRequest?.canPublish)
        assertEquals("reason", remote.banRequest?.reason)
        assertEquals(60, remote.banRequest?.deleteMessageSeconds)
        assertEquals(5, remote.inviteRequest?.maximumUses)
    }

    @Test
    fun validationForEveryOperationHappensBeforeCredentialOrRemoteAccess() = runTest {
        val deployment = f.deployment()
        val store = FakeCommunitySessionStore()
        val remote = FakeCommunityRemoteDataSource()
        val repository = DefaultCommunityRepository(remote, store)
        val invalidCalls: List<suspend () -> OperationResult<*>> = listOf(
            { repository.updateServer(deployment, "!", ServerUpdateRequest()) },
            { repository.createChannel(deployment, "!", ChannelCreateRequest(ChannelKind.TEXT, " ")) },
            { repository.updateChannel(deployment, "!", ChannelUpdateRequest(name = FieldUpdate.Set(" "))) },
            { repository.deleteChannel(deployment, "!") },
            { repository.replaceCategories(deployment, "!", CategoryReplacementRequest(emptyList())) },
            { repository.createRole(deployment, "!", RoleCreateRequest(" ")) },
            { repository.updateRole(deployment, "!", "!", RoleUpdateRequest(name = FieldUpdate.Set(" "))) },
            { repository.deleteRole(deployment, "!", "!") },
            {
                repository.setRolePermissions(
                    deployment,
                    "!",
                    SetRolePermissionsRequest(
                        "!",
                        com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride(0, 0)
                    )
                )
            },
            { repository.setDefaultPermissions(deployment, "!", SetDefaultPermissionsRequest(0)) },
            { repository.listMembers(deployment, "!", false) },
            { repository.editMember(deployment, "!", "!", MemberEditRequest()) },
            { repository.kickMember(deployment, "!", "!") },
            { repository.banMember(deployment, "!", "!", BanMemberRequest(deleteMessageSeconds = -1)) },
            { repository.resolveInvite(deployment, "bad code") },
            { repository.joinInvite(deployment, "bad code") },
            { repository.createInvite(deployment, "!", CreateInviteRequest(maximumUses = 0)) },
            { repository.listInvites(deployment, "!") },
            { repository.revokeInvite(deployment, "bad code") },
        )

        invalidCalls.forEach { call ->
            assertEquals(
                com.rdxlabs.stonks.core.error.AppErrorCode.INVALID_INPUT,
                assertIs<OperationResult.Failure>(call()).error.code
            )
        }
        assertTrue(store.readKeys.isEmpty())
        assertTrue(remote.calls.isEmpty())
    }
}

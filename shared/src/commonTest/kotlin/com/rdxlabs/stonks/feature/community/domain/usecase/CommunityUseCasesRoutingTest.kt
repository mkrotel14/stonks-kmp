package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CommunityUseCasesRoutingTest {
    private val f = CommunityUseCaseFixtures

    @Test
    fun allNineteenOperationsRouteTheirCompleteArguments() = runTest {
        val repository = FakeCommunityRepository()
        val snapshot = f.snapshot(ownerId = f.ACTOR_ID)

        assertIs<OperationResult.Success<*>>(
            UpdateServerUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.serverUpdate
            )
        )
        assertIs<OperationResult.Success<*>>(
            CreateChannelUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.channelCreate
            )
        )
        assertIs<OperationResult.Success<*>>(
            UpdateChannelUseCase(repository)(
                f.deployment,
                snapshot,
                f.CHANNEL_ID,
                f.channelUpdate
            )
        )
        assertIs<OperationResult.Success<*>>(DeleteChannelUseCase(repository)(f.deployment, snapshot, f.CHANNEL_ID))
        assertIs<OperationResult.Success<*>>(
            ReplaceCategoriesUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.categories
            )
        )
        assertIs<OperationResult.Success<*>>(
            CreateRoleUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.roleCreate
            )
        )
        assertIs<OperationResult.Success<*>>(
            UpdateRoleUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.TARGET_ROLE,
                f.roleUpdate
            )
        )
        assertIs<OperationResult.Success<*>>(
            DeleteRoleUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.TARGET_ROLE
            )
        )
        assertIs<OperationResult.Success<*>>(
            SetRolePermissionsUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.rolePermissions
            )
        )
        assertIs<OperationResult.Success<*>>(
            SetDefaultPermissionsUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.defaultPermissions
            )
        )
        assertIs<OperationResult.Success<*>>(ListMembersUseCase(repository)(f.deployment, snapshot, f.SERVER_ID, true))
        assertIs<OperationResult.Success<*>>(
            EditMemberUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.TARGET_ID,
                f.memberEdit
            )
        )
        assertIs<OperationResult.Success<*>>(
            KickMemberUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.TARGET_ID
            )
        )
        assertIs<OperationResult.Success<*>>(
            BanMemberUseCase(repository)(
                f.deployment,
                snapshot,
                f.SERVER_ID,
                f.TARGET_ID,
                f.ban
            )
        )
        assertIs<OperationResult.Success<*>>(ResolveInviteUseCase(repository)(f.deployment, f.CODE))
        assertIs<OperationResult.Success<*>>(JoinInviteUseCase(repository)(f.deployment, f.CODE))
        assertIs<OperationResult.Success<*>>(
            CreateInviteUseCase(repository)(
                f.deployment,
                snapshot,
                f.CHANNEL_ID,
                f.inviteRequest
            )
        )
        assertIs<OperationResult.Success<*>>(ListInvitesUseCase(repository)(f.deployment, snapshot, f.SERVER_ID))
        assertIs<OperationResult.Success<*>>(RevokeInviteUseCase(repository)(f.deployment, f.CODE))

        assertEquals(
            listOf(
                "updateServer",
                "createChannel",
                "updateChannel",
                "deleteChannel",
                "replaceCategories",
                "createRole",
                "updateRole",
                "deleteRole",
                "setRolePermissions",
                "setDefaultPermissions",
                "listMembers",
                "editMember",
                "kickMember",
                "banMember",
                "resolveInvite",
                "joinInvite",
                "createInvite",
                "listInvites",
                "revokeInvite"
            ),
            repository.calls.map { it.operation },
        )
        assertEquals(listOf(f.deployment, f.SERVER_ID, f.serverUpdate), repository.calls[0].arguments)
        assertEquals(listOf(f.deployment, f.SERVER_ID, f.TARGET_ROLE, f.roleUpdate), repository.calls[6].arguments)
        assertEquals(listOf(f.deployment, f.SERVER_ID, f.TARGET_ID, f.memberEdit), repository.calls[11].arguments)
        assertEquals(listOf(f.deployment, f.SERVER_ID, true), repository.calls[10].arguments)
        assertEquals(listOf(f.deployment, f.CODE), repository.calls[14].arguments)
    }

    @Test
    fun eachAuthorizedOperationChecksItsExactRequiredPermission() = runTest {
        suspend fun allowed(
            permission: Permission?,
            invoke: suspend (FakeCommunityRepository, com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot) -> OperationResult<*>
        ) {
            val repository = FakeCommunityRepository()
            val snapshot = if (permission == null) f.snapshot() else f.snapshot(permission)
            assertIs<OperationResult.Success<*>>(invoke(repository, snapshot))
            assertEquals(1, repository.calls.size)
        }

        allowed(Permission.MANAGE_SERVER) { r, s ->
            UpdateServerUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.serverUpdate
            )
        }
        allowed(Permission.MANAGE_CHANNEL) { r, s ->
            CreateChannelUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.channelCreate
            )
        }
        allowed(Permission.MANAGE_CHANNEL) { r, s ->
            UpdateChannelUseCase(r)(
                f.deployment,
                s,
                f.CHANNEL_ID,
                f.channelUpdate
            )
        }
        allowed(Permission.MANAGE_CHANNEL) { r, s -> DeleteChannelUseCase(r)(f.deployment, s, f.CHANNEL_ID) }
        allowed(Permission.MANAGE_CHANNEL) { r, s ->
            ReplaceCategoriesUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.categories
            )
        }
        allowed(Permission.MANAGE_ROLE) { r, s -> CreateRoleUseCase(r)(f.deployment, s, f.SERVER_ID, f.roleCreate) }
        allowed(Permission.MANAGE_ROLE) { r, s ->
            UpdateRoleUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.TARGET_ROLE,
                f.roleUpdate
            )
        }
        allowed(Permission.MANAGE_ROLE) { r, s -> DeleteRoleUseCase(r)(f.deployment, s, f.SERVER_ID, f.TARGET_ROLE) }
        allowed(Permission.MANAGE_PERMISSIONS) { r, s ->
            SetRolePermissionsUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.rolePermissions
            )
        }
        allowed(Permission.MANAGE_PERMISSIONS) { r, s ->
            SetDefaultPermissionsUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.defaultPermissions
            )
        }
        allowed(null) { r, s -> ListMembersUseCase(r)(f.deployment, s, f.SERVER_ID) }
        allowed(Permission.MANAGE_NICKNAMES) { r, s ->
            EditMemberUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.TARGET_ID,
                f.memberEdit
            )
        }
        allowed(Permission.KICK_MEMBERS) { r, s -> KickMemberUseCase(r)(f.deployment, s, f.SERVER_ID, f.TARGET_ID) }
        allowed(Permission.BAN_MEMBERS) { r, s ->
            BanMemberUseCase(r)(
                f.deployment,
                s,
                f.SERVER_ID,
                f.TARGET_ID,
                f.ban
            )
        }
        allowed(Permission.INVITE_OTHERS) { r, s ->
            CreateInviteUseCase(r)(
                f.deployment,
                s,
                f.CHANNEL_ID,
                f.inviteRequest
            )
        }
        allowed(Permission.MANAGE_SERVER) { r, s -> ListInvitesUseCase(r)(f.deployment, s, f.SERVER_ID) }
    }

    @Test
    fun multiFieldMemberEditRequiresEveryPermissionAndPassesRequestUnchanged() = runTest {
        val request = MemberEditRequest(
            nickname = FieldUpdate.Set("Nick"),
            pronouns = FieldUpdate.Clear,
            avatarFileId = FieldUpdate.Clear,
            roleIds = FieldUpdate.Set(listOf(f.TARGET_ROLE)),
            timeoutUntil = FieldUpdate.Set("2099-01-01T00:00:00Z"),
            canPublish = FieldUpdate.Set(false),
            canReceive = FieldUpdate.Set(false),
            voiceChannelId = FieldUpdate.Set(f.CHANNEL_ID),
        )
        val required = arrayOf(
            Permission.MANAGE_NICKNAMES, Permission.REMOVE_AVATARS, Permission.ASSIGN_ROLES,
            Permission.TIMEOUT_MEMBERS, Permission.MUTE_MEMBERS, Permission.DEAFEN_MEMBERS, Permission.MOVE_MEMBERS,
        )
        val repository = FakeCommunityRepository()

        assertIs<OperationResult.Success<*>>(
            EditMemberUseCase(repository)(f.deployment, f.snapshot(*required), f.SERVER_ID, f.TARGET_ID, request),
        )
        assertEquals(request, repository.calls.single().arguments.last())

        required.forEach { missing ->
            val deniedRepository = FakeCommunityRepository()
            val permissions = required.filterNot { it == missing }.toTypedArray()
            assertIs<OperationResult.Failure>(
                EditMemberUseCase(deniedRepository)(
                    f.deployment,
                    f.snapshot(*permissions),
                    f.SERVER_ID,
                    f.TARGET_ID,
                    request
                ),
            )
            assertEquals(0, deniedRepository.calls.size)
        }
    }

    @Test
    fun inviteResolutionJoinAndRevokeArePurePassThroughOperations() = runTest {
        val repository = FakeCommunityRepository()
        assertEquals(
            repository.resolved,
            assertIs<OperationResult.Success<*>>(ResolveInviteUseCase(repository)(f.deployment, f.CODE)).value
        )
        assertEquals(
            repository.joined,
            assertIs<OperationResult.Success<*>>(JoinInviteUseCase(repository)(f.deployment, f.CODE)).value
        )
        assertIs<OperationResult.Success<Unit>>(RevokeInviteUseCase(repository)(f.deployment, f.CODE))
        assertEquals(listOf("resolveInvite", "joinInvite", "revokeInvite"), repository.calls.map { it.operation })
        repository.calls.forEach { assertEquals(listOf(f.deployment, f.CODE), it.arguments) }
    }
}

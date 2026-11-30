package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CommunityUseCasesAuthorizationTest {
    private val f = CommunityUseCaseFixtures

    @Test
    fun deniedPermissionsPreventEveryProtectedRepositoryOperation() = runTest {
        val repository = FakeCommunityRepository()
        val denied = f.snapshot()
        val calls: List<suspend () -> OperationResult<*>> = listOf(
            { UpdateServerUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.serverUpdate) },
            { CreateChannelUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.channelCreate) },
            { UpdateChannelUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.channelUpdate) },
            { DeleteChannelUseCase(repository)(f.deployment, denied, f.CHANNEL_ID) },
            { ReplaceCategoriesUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.categories) },
            { CreateRoleUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.roleCreate) },
            { UpdateRoleUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.TARGET_ROLE, f.roleUpdate) },
            { DeleteRoleUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.TARGET_ROLE) },
            { SetRolePermissionsUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.rolePermissions) },
            { SetDefaultPermissionsUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.defaultPermissions) },
            { EditMemberUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.TARGET_ID, f.memberEdit) },
            { KickMemberUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.TARGET_ID) },
            { BanMemberUseCase(repository)(f.deployment, denied, f.SERVER_ID, f.TARGET_ID, f.ban) },
            { CreateInviteUseCase(repository)(f.deployment, denied, f.CHANNEL_ID, f.inviteRequest) },
            { ListInvitesUseCase(repository)(f.deployment, denied, f.SERVER_ID) },
        )
        calls.forEach { assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(it()).error.code) }
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun missingGatewayContextPreventsRepositoryAccessIncludingMemberListing() = runTest {
        val repository = FakeCommunityRepository()
        val missing = f.snapshot().copy(servers = emptyMap(), channels = emptyMap(), members = emptyMap())

        assertEquals(
            AppErrorCode.NOT_FOUND,
            assertIs<OperationResult.Failure>(
                ListMembersUseCase(repository)(
                    f.deployment,
                    missing,
                    f.SERVER_ID
                )
            ).error.code
        )
        assertEquals(
            AppErrorCode.NOT_FOUND,
            assertIs<OperationResult.Failure>(
                CreateInviteUseCase(repository)(
                    f.deployment,
                    missing,
                    f.CHANNEL_ID,
                    f.inviteRequest
                )
            ).error.code
        )
        assertEquals(
            AppErrorCode.NOT_FOUND,
            assertIs<OperationResult.Failure>(
                UpdateRoleUseCase(repository)(
                    f.deployment,
                    missing,
                    f.SERVER_ID,
                    f.TARGET_ROLE,
                    f.roleUpdate
                )
            ).error.code
        )
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun selfOwnerAndHierarchySafeguardsPreventRepositoryAccess() = runTest {
        val repository = FakeCommunityRepository()
        val kickSnapshot = f.snapshot(com.rdxlabs.stonks.feature.permission.domain.model.Permission.KICK_MEMBERS)
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            assertIs<OperationResult.Failure>(
                KickMemberUseCase(repository)(
                    f.deployment,
                    kickSnapshot,
                    f.SERVER_ID,
                    f.ACTOR_ID
                )
            ).error.code
        )

        val banSnapshot = f.snapshot(com.rdxlabs.stonks.feature.permission.domain.model.Permission.BAN_MEMBERS)
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            assertIs<OperationResult.Failure>(
                BanMemberUseCase(repository)(
                    f.deployment,
                    banSnapshot,
                    f.SERVER_ID,
                    f.OWNER_ID,
                    f.ban
                )
            ).error.code
        )

        val roleSnapshot = f.snapshot(com.rdxlabs.stonks.feature.permission.domain.model.Permission.MANAGE_ROLE)
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            assertIs<OperationResult.Failure>(
                UpdateRoleUseCase(repository)(
                    f.deployment,
                    roleSnapshot,
                    f.SERVER_ID,
                    f.ACTOR_ROLE,
                    f.roleUpdate
                )
            ).error.code
        )

        val selfRoleEdit = MemberEditRequest(roleIds = FieldUpdate.Set(listOf(f.TARGET_ROLE)))
        val editSnapshot = f.snapshot(com.rdxlabs.stonks.feature.permission.domain.model.Permission.ASSIGN_ROLES)
        assertEquals(
            AppErrorCode.UNAUTHORIZED,
            assertIs<OperationResult.Failure>(
                EditMemberUseCase(repository)(
                    f.deployment,
                    editSnapshot,
                    f.SERVER_ID,
                    f.ACTOR_ID,
                    selfRoleEdit
                )
            ).error.code
        )
        assertTrue(repository.calls.isEmpty())
    }
}

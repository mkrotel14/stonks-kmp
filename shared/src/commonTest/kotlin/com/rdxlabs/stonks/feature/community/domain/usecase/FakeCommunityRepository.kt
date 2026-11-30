package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.*
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.*

internal class FakeCommunityRepository : CommunityRepository {
    data class Call(val operation: String, val arguments: List<Any?>)

    val calls = mutableListOf<Call>()
    var failure: OperationResult.Failure? = null
    var throwable: Throwable? = null

    val server = Server("server1", "Server", null, null, null, "owner1", listOf("channel1"), emptyList(), 0, emptyMap())
    val channel = Channel(
        "channel1",
        "TextChannel",
        "general",
        null,
        "server1",
        emptyList(),
        null,
        null,
        null,
        null,
        emptyMap(),
        null,
        false
    )
    val role = Role("targetrole", "Role", 10, null, false, null, PermissionOverride(0, 0))
    val directory = MemberDirectory(emptyList())
    val invite = CommunityInvite("invite-code", "server1", "channel1", "actor1", null, 0, null)
    val resolved =
        ResolvedInvite.Server("invite-code", "server1", "Server", null, null, null, null, null, null, null, 0)
    val joined = InviteJoinResult.ServerCommunity(server, listOf(channel))

    private fun <T> result(operation: String, value: T, vararg arguments: Any?): OperationResult<T> {
        calls += Call(operation, arguments.toList())
        throwable?.let { throw it }
        return failure ?: OperationResult.Success(value)
    }

    override suspend fun updateServer(deployment: Deployment, serverId: String, request: ServerUpdateRequest) =
        result("updateServer", server, deployment, serverId, request)

    override suspend fun createChannel(deployment: Deployment, serverId: String, request: ChannelCreateRequest) =
        result("createChannel", channel, deployment, serverId, request)

    override suspend fun updateChannel(deployment: Deployment, channelId: String, request: ChannelUpdateRequest) =
        result("updateChannel", channel, deployment, channelId, request)

    override suspend fun deleteChannel(deployment: Deployment, channelId: String) =
        result("deleteChannel", Unit, deployment, channelId)

    override suspend fun replaceCategories(
        deployment: Deployment,
        serverId: String,
        request: CategoryReplacementRequest
    ) = result("replaceCategories", server, deployment, serverId, request)

    override suspend fun createRole(deployment: Deployment, serverId: String, request: RoleCreateRequest) =
        result("createRole", RoleCreationResult(role.id, role), deployment, serverId, request)

    override suspend fun updateRole(
        deployment: Deployment,
        serverId: String,
        roleId: String,
        request: RoleUpdateRequest
    ) = result("updateRole", role, deployment, serverId, roleId, request)

    override suspend fun deleteRole(deployment: Deployment, serverId: String, roleId: String) =
        result("deleteRole", Unit, deployment, serverId, roleId)

    override suspend fun setRolePermissions(
        deployment: Deployment,
        serverId: String,
        request: SetRolePermissionsRequest
    ) = result("setRolePermissions", server, deployment, serverId, request)

    override suspend fun setDefaultPermissions(
        deployment: Deployment,
        serverId: String,
        request: SetDefaultPermissionsRequest
    ) = result("setDefaultPermissions", server, deployment, serverId, request)

    override suspend fun setChannelRolePermissions(
        deployment: Deployment,
        channelId: String,
        request: SetRolePermissionsRequest
    ) = result("setChannelRolePermissions", channel, deployment, channelId, request)

    override suspend fun setChannelDefaultPermissions(
        deployment: Deployment,
        channelId: String,
        permissions: PermissionOverride
    ) = result("setChannelDefaultPermissions", channel, deployment, channelId, permissions)

    override suspend fun listMembers(deployment: Deployment, serverId: String, excludeOffline: Boolean) =
        result("listMembers", directory, deployment, serverId, excludeOffline)

    override suspend fun editMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
        request: MemberEditRequest
    ) = result("editMember", Unit, deployment, serverId, userId, request)

    override suspend fun kickMember(deployment: Deployment, serverId: String, userId: String) =
        result("kickMember", Unit, deployment, serverId, userId)

    override suspend fun banMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
        request: BanMemberRequest
    ) = result("banMember", Unit, deployment, serverId, userId, request)

    override suspend fun resolveInvite(deployment: Deployment, code: String) =
        result("resolveInvite", resolved, deployment, code)

    override suspend fun joinInvite(deployment: Deployment, code: String) =
        result("joinInvite", joined, deployment, code)

    override suspend fun createInvite(deployment: Deployment, channelId: String, request: CreateInviteRequest) =
        result("createInvite", invite, deployment, channelId, request)

    override suspend fun listInvites(deployment: Deployment, serverId: String) =
        result("listInvites", listOf(invite), deployment, serverId)

    override suspend fun revokeInvite(deployment: Deployment, code: String) =
        result("revokeInvite", Unit, deployment, code)
}

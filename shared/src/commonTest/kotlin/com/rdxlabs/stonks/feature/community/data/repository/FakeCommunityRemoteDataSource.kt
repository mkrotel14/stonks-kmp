package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.feature.community.data.dto.*
import com.rdxlabs.stonks.feature.community.data.source.CommunityRemoteDataSource
import com.rdxlabs.stonks.feature.community.data.source.RemoteJoinedInvite

internal class FakeCommunityRemoteDataSource : CommunityRemoteDataSource {
    data class Call(val operation: String, val apiUrl: String, val token: String, val ids: List<String> = emptyList())

    val calls = mutableListOf<Call>()
    var failure: Throwable? = null
    var server = CommunityRepositoryFixtures.serverDto()
    var channel = CommunityRepositoryFixtures.channelDto()
    var createdRole = CreatedRoleDto(id = CommunityRepositoryFixtures.ROLE_ID, name = "Role", rank = 2)
    var role = RoleDto("Role", rank = 2)
    var directory = MemberDirectoryDto(
        users = listOf(CommunityRepositoryFixtures.userDto()),
        members = listOf(CommunityRepositoryFixtures.memberDto()),
    )
    var preview = InvitePreviewDto(
        code = CommunityRepositoryFixtures.CODE,
        serverId = CommunityRepositoryFixtures.SERVER_ID,
        serverName = "Server",
        memberCount = 4,
    )
    var joined: RemoteJoinedInvite = RemoteJoinedInvite.Server(JoinedInviteDto(server, listOf(channel)))
    var invite = CommunityRepositoryFixtures.inviteDto()
    var invites = listOf(invite)

    val updateServerRequests = mutableListOf<UpdateServerRequestDto>()
    var createChannelRequest: CreateChannelRequestDto? = null
    var updateChannelRequest: UpdateChannelRequestDto? = null
    var updateRoleRequest: UpdateRoleRequestDto? = null
    var permissionRequest: PermissionRequestDto? = null
    var defaultPermissionRequest: DefaultServerPermissionRequestDto? = null
    var memberRequest: UpdateMemberRequestDto? = null
    var banRequest: BanMemberRequestDto? = null
    var inviteRequest: CreateInviteRequestDto? = null

    private fun record(operation: String, apiUrl: String, token: String, vararg ids: String) {
        calls += Call(operation, apiUrl, token, ids.toList())
        failure?.let { throw it }
    }

    override suspend fun updateServer(
        apiUrl: String,
        token: String,
        serverId: String,
        request: UpdateServerRequestDto
    ): ServerDto {
        record("updateServer", apiUrl, token, serverId); updateServerRequests += request; return server
    }

    override suspend fun createChannel(
        apiUrl: String,
        token: String,
        serverId: String,
        request: CreateChannelRequestDto
    ): ChannelDto {
        record("createChannel", apiUrl, token, serverId); createChannelRequest = request; return channel
    }

    override suspend fun updateChannel(
        apiUrl: String,
        token: String,
        channelId: String,
        request: UpdateChannelRequestDto
    ): ChannelDto {
        record("updateChannel", apiUrl, token, channelId); updateChannelRequest = request; return channel
    }

    override suspend fun deleteChannel(apiUrl: String, token: String, channelId: String) =
        record("deleteChannel", apiUrl, token, channelId)

    override suspend fun createRole(
        apiUrl: String,
        token: String,
        serverId: String,
        request: CreateRoleRequestDto
    ): CreatedRoleDto {
        record("createRole", apiUrl, token, serverId); return createdRole
    }

    override suspend fun updateRole(
        apiUrl: String,
        token: String,
        serverId: String,
        roleId: String,
        request: UpdateRoleRequestDto
    ): RoleDto {
        record("updateRole", apiUrl, token, serverId, roleId); updateRoleRequest = request; return role
    }

    override suspend fun deleteRole(apiUrl: String, token: String, serverId: String, roleId: String) =
        record("deleteRole", apiUrl, token, serverId, roleId)

    override suspend fun setRolePermissions(
        apiUrl: String,
        token: String,
        serverId: String,
        roleId: String,
        request: PermissionRequestDto
    ): ServerDto {
        record("setRolePermissions", apiUrl, token, serverId, roleId); permissionRequest = request; return server
    }

    override suspend fun setDefaultPermissions(
        apiUrl: String,
        token: String,
        serverId: String,
        request: DefaultServerPermissionRequestDto
    ): ServerDto {
        record("setDefaultPermissions", apiUrl, token, serverId); defaultPermissionRequest = request; return server
    }

    override suspend fun setChannelRolePermissions(
        apiUrl: String,
        token: String,
        channelId: String,
        roleId: String,
        request: PermissionRequestDto
    ): ChannelDto {
        record("setChannelRolePermissions", apiUrl, token, channelId, roleId); permissionRequest = request
        return channel
    }

    override suspend fun setChannelDefaultPermissions(
        apiUrl: String,
        token: String,
        channelId: String,
        request: PermissionRequestDto
    ): ChannelDto {
        record("setChannelDefaultPermissions", apiUrl, token, channelId); permissionRequest = request
        return channel
    }

    override suspend fun listMembers(
        apiUrl: String,
        token: String,
        serverId: String,
        excludeOffline: Boolean
    ): MemberDirectoryDto {
        record("listMembers:$excludeOffline", apiUrl, token, serverId); return directory
    }

    override suspend fun editMember(
        apiUrl: String,
        token: String,
        serverId: String,
        userId: String,
        request: UpdateMemberRequestDto
    ) {
        record("editMember", apiUrl, token, serverId, userId); memberRequest = request
    }

    override suspend fun kickMember(apiUrl: String, token: String, serverId: String, userId: String) =
        record("kickMember", apiUrl, token, serverId, userId)

    override suspend fun banMember(
        apiUrl: String,
        token: String,
        serverId: String,
        userId: String,
        request: BanMemberRequestDto
    ) {
        record("banMember", apiUrl, token, serverId, userId); banRequest = request
    }

    override suspend fun resolveInvite(apiUrl: String, token: String, code: String): InvitePreviewDto {
        record("resolveInvite", apiUrl, token, code); return preview
    }

    override suspend fun joinInvite(apiUrl: String, token: String, code: String): RemoteJoinedInvite {
        record("joinInvite", apiUrl, token, code); return joined
    }

    override suspend fun createInvite(
        apiUrl: String,
        token: String,
        channelId: String,
        request: CreateInviteRequestDto
    ): InviteDto {
        record("createInvite", apiUrl, token, channelId); inviteRequest = request; return invite
    }

    override suspend fun listInvites(apiUrl: String, token: String, serverId: String): List<InviteDto> {
        record("listInvites", apiUrl, token, serverId); return invites
    }

    override suspend fun revokeInvite(apiUrl: String, token: String, code: String) =
        record("revokeInvite", apiUrl, token, code)
}

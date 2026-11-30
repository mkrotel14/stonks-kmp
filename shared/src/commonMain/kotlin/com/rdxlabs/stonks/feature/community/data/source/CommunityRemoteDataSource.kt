package com.rdxlabs.stonks.feature.community.data.source

import com.rdxlabs.stonks.feature.community.data.dto.BanMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.ChannelDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateInviteRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreatedRoleDto
import com.rdxlabs.stonks.feature.community.data.dto.DefaultServerPermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.InviteDto
import com.rdxlabs.stonks.feature.community.data.dto.InvitePreviewDto
import com.rdxlabs.stonks.feature.community.data.dto.JoinedInviteDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberDirectoryDto

import com.rdxlabs.stonks.feature.community.data.dto.PermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.RoleDto
import com.rdxlabs.stonks.feature.community.data.dto.ServerDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateServerRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UserDto

internal interface CommunityRemoteDataSource {
    suspend fun updateServer(
        apiUrl: String,
        token: String,
        serverId: String,
        request: UpdateServerRequestDto
    ): ServerDto

    suspend fun createChannel(
        apiUrl: String,
        token: String,
        serverId: String,
        request: CreateChannelRequestDto
    ): ChannelDto

    suspend fun updateChannel(
        apiUrl: String,
        token: String,
        channelId: String,
        request: UpdateChannelRequestDto
    ): ChannelDto

    suspend fun deleteChannel(apiUrl: String, token: String, channelId: String)

    suspend fun createRole(
        apiUrl: String,
        token: String,
        serverId: String,
        request: CreateRoleRequestDto
    ): CreatedRoleDto

    suspend fun updateRole(
        apiUrl: String,
        token: String,
        serverId: String,
        roleId: String,
        request: UpdateRoleRequestDto,
    ): RoleDto

    suspend fun deleteRole(apiUrl: String, token: String, serverId: String, roleId: String)

    suspend fun setRolePermissions(
        apiUrl: String,
        token: String,
        serverId: String,
        roleId: String,
        request: PermissionRequestDto,
    ): ServerDto

    suspend fun setDefaultPermissions(
        apiUrl: String,
        token: String,
        serverId: String,
        request: DefaultServerPermissionRequestDto,
    ): ServerDto

    suspend fun setChannelRolePermissions(
        apiUrl: String,
        token: String,
        channelId: String,
        roleId: String,
        request: PermissionRequestDto,
    ): ChannelDto

    suspend fun setChannelDefaultPermissions(
        apiUrl: String,
        token: String,
        channelId: String,
        request: PermissionRequestDto,
    ): ChannelDto

    suspend fun listMembers(
        apiUrl: String,
        token: String,
        serverId: String,
        excludeOffline: Boolean
    ): MemberDirectoryDto

    suspend fun editMember(
        apiUrl: String,
        token: String,
        serverId: String,
        userId: String,
        request: UpdateMemberRequestDto,
    )

    suspend fun kickMember(apiUrl: String, token: String, serverId: String, userId: String)

    suspend fun banMember(
        apiUrl: String,
        token: String,
        serverId: String,
        userId: String,
        request: BanMemberRequestDto,
    )

    suspend fun resolveInvite(apiUrl: String, token: String, code: String): InvitePreviewDto

    suspend fun joinInvite(apiUrl: String, token: String, code: String): RemoteJoinedInvite

    suspend fun createInvite(
        apiUrl: String,
        token: String,
        channelId: String,
        request: CreateInviteRequestDto,
    ): InviteDto

    suspend fun listInvites(apiUrl: String, token: String, serverId: String): List<InviteDto>

    suspend fun revokeInvite(apiUrl: String, token: String, code: String)
}


internal sealed interface RemoteJoinedInvite {
    data class Server(val value: JoinedInviteDto) : RemoteJoinedInvite

    data class Group(
        val channel: ChannelDto,
        val users: List<UserDto>,
    ) : RemoteJoinedInvite
}

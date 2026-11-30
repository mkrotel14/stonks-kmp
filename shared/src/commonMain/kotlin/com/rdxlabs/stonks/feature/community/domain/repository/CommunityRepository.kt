package com.rdxlabs.stonks.feature.community.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.CategoryReplacementRequest

import com.rdxlabs.stonks.feature.community.domain.model.CommunityInvite
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.model.InviteJoinResult
import com.rdxlabs.stonks.feature.community.domain.model.MemberDirectory
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.model.ResolvedInvite
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreationResult
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetDefaultPermissionsRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride

import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server

public interface CommunityRepository {
    public suspend fun updateServer(
        deployment: Deployment,
        serverId: String,
        request: ServerUpdateRequest,
    ): OperationResult<Server>

    public suspend fun createChannel(
        deployment: Deployment,
        serverId: String,
        request: ChannelCreateRequest,
    ): OperationResult<Channel>

    public suspend fun updateChannel(
        deployment: Deployment,
        channelId: String,
        request: ChannelUpdateRequest,
    ): OperationResult<Channel>

    public suspend fun deleteChannel(
        deployment: Deployment,
        channelId: String,
    ): OperationResult<Unit>

    public suspend fun replaceCategories(
        deployment: Deployment,
        serverId: String,
        request: CategoryReplacementRequest,
    ): OperationResult<Server>

    public suspend fun createRole(
        deployment: Deployment,
        serverId: String,
        request: RoleCreateRequest,
    ): OperationResult<RoleCreationResult>

    public suspend fun updateRole(
        deployment: Deployment,
        serverId: String,
        roleId: String,
        request: RoleUpdateRequest,
    ): OperationResult<Role>

    public suspend fun deleteRole(
        deployment: Deployment,
        serverId: String,
        roleId: String,
    ): OperationResult<Unit>

    public suspend fun setRolePermissions(
        deployment: Deployment,
        serverId: String,
        request: SetRolePermissionsRequest,
    ): OperationResult<Server>

    public suspend fun setDefaultPermissions(
        deployment: Deployment,
        serverId: String,
        request: SetDefaultPermissionsRequest,
    ): OperationResult<Server>

    public suspend fun setChannelRolePermissions(
        deployment: Deployment,
        channelId: String,
        request: SetRolePermissionsRequest,
    ): OperationResult<Channel>

    public suspend fun setChannelDefaultPermissions(
        deployment: Deployment,
        channelId: String,
        permissions: PermissionOverride,
    ): OperationResult<Channel>

    public suspend fun listMembers(
        deployment: Deployment,
        serverId: String,
        excludeOffline: Boolean = false,
    ): OperationResult<MemberDirectory>

    public suspend fun editMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
        request: MemberEditRequest,
    ): OperationResult<Unit>

    public suspend fun kickMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
    ): OperationResult<Unit>

    public suspend fun banMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
        request: BanMemberRequest,
    ): OperationResult<Unit>

    public suspend fun resolveInvite(
        deployment: Deployment,
        code: String,
    ): OperationResult<ResolvedInvite>

    public suspend fun joinInvite(
        deployment: Deployment,
        code: String,
    ): OperationResult<InviteJoinResult>

    public suspend fun createInvite(
        deployment: Deployment,
        channelId: String,
        request: CreateInviteRequest,
    ): OperationResult<CommunityInvite>

    public suspend fun listInvites(
        deployment: Deployment,
        serverId: String,
    ): OperationResult<List<CommunityInvite>>

    public suspend fun revokeInvite(
        deployment: Deployment,
        code: String,
    ): OperationResult<Unit>
}

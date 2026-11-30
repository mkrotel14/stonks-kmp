package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.community.data.dto.*
import com.rdxlabs.stonks.feature.community.data.source.RemoteJoinedInvite
import com.rdxlabs.stonks.feature.community.domain.model.*
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.gateway.domain.model.Category
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride

internal object CommunityRepositoryFixtures {
    const val SERVER_ID = "server1"
    const val CHANNEL_ID = "channel1"
    const val USER_ID = "user1"
    const val ROLE_ID = "role1"
    const val CODE = "invite-code"

    fun deployment(api: String = "https://one.example/api") = Deployment(
        url = "https://one.example",
        displayName = "One",
        official = false,
        apiVersion = "0.8",
        capabilities = DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1_000_000),
        endpoints = DeploymentEndpoints(api, "wss://one.example", null, null, null, false),
    )

    fun serverDto() = ServerDto(
        id = SERVER_ID,
        name = "Server",
        description = "Description",
        owner = "owner1",
        channels = listOf(CHANNEL_ID),
        categories = listOf(CategoryDto("category1", "General", listOf(CHANNEL_ID))),
        defaultPermissions = 7,
        roles = mapOf(ROLE_ID to RoleDto("Role", rank = 2, colour = "blue")),
    )

    fun channelDto() = ChannelDto(
        id = CHANNEL_ID,
        type = "TextChannel",
        name = "general",
        description = "Chat",
        server = SERVER_ID,
        nsfw = true,
    )

    fun inviteDto() = InviteDto(CODE, SERVER_ID, CHANNEL_ID, USER_ID, 5, 2, "tomorrow")
    fun userDto() = UserDto(USER_ID, "alice", displayName = "Alice", online = true)
    fun memberDto() = MemberDto(MemberIdDto(SERVER_ID, USER_ID), nickname = "Al", roles = listOf(ROLE_ID))

    val serverUpdate = ServerUpdateRequest(name = FieldUpdate.Set("Renamed"), description = FieldUpdate.Clear)
    val channelCreate = ChannelCreateRequest(ChannelKind.TEXT, "general", "Chat", true)
    val channelUpdate = ChannelUpdateRequest(name = FieldUpdate.Set("news"), description = FieldUpdate.Clear)
    val categoryReplacement = CategoryReplacementRequest(listOf(Category("category1", "General", listOf(CHANNEL_ID))))
    val roleCreate = RoleCreateRequest("Moderators")
    val roleUpdate = RoleUpdateRequest(name = FieldUpdate.Set("Helpers"), iconFileId = FieldUpdate.Clear)
    val rolePermissions = SetRolePermissionsRequest(ROLE_ID, PermissionOverride(allow = 3, deny = 4))
    val defaultPermissions = SetDefaultPermissionsRequest(9)
    val memberEdit = MemberEditRequest(
        nickname = FieldUpdate.Set("Alice"),
        pronouns = FieldUpdate.Clear,
        roleIds = FieldUpdate.Set(listOf(ROLE_ID)),
        canPublish = FieldUpdate.Set(false),
    )
    val ban = BanMemberRequest("reason", 60)
    val createInvite = CreateInviteRequest(5, "tomorrow")
}

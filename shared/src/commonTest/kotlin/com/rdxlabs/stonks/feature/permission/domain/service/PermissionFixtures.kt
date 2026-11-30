package com.rdxlabs.stonks.feature.permission.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionSet

internal object PermissionFixtures {
    const val NOW: Long = 1_700_000_000_000L
    const val CURRENT_USER_ID: String = "user"
    const val SERVER_ID: String = "server"
    const val CHANNEL_ID: String = "channel"

    val fixedClock = PermissionClock { NOW }

    fun bits(vararg permissions: Permission): Long = PermissionSet.of(*permissions).rawValue

    fun override(
        allow: Long = 0,
        deny: Long = 0,
    ): PermissionOverride = PermissionOverride(allow = allow, deny = deny)

    fun user(
        id: String = CURRENT_USER_ID,
        privileged: Boolean = false,
    ): User = User(
        id = id,
        username = "name-$id",
        discriminator = null,
        displayName = null,
        pronouns = null,
        avatar = null,
        status = null,
        online = true,
        privileged = privileged,
        relationship = null,
        botOwnerId = null,
    )

    fun role(
        id: String,
        rank: Long? = 0,
        permissions: PermissionOverride = override(),
    ): Role = Role(
        id = id,
        name = "Role $id",
        rank = rank,
        colour = null,
        hoist = false,
        icon = null,
        permissions = permissions,
    )

    fun server(
        id: String = SERVER_ID,
        ownerId: String = "owner",
        defaultPermissions: Long = bits(Permission.VIEW_CHANNEL),
        roles: Map<String, Role> = emptyMap(),
    ): Server = Server(
        id = id,
        name = "Server $id",
        description = null,
        icon = null,
        banner = null,
        ownerId = ownerId,
        channelIds = listOf(CHANNEL_ID),
        categories = emptyList(),
        defaultPermissions = defaultPermissions,
        roles = roles,
    )

    fun member(
        serverId: String = SERVER_ID,
        userId: String = CURRENT_USER_ID,
        roleIds: List<String> = emptyList(),
        timeout: String? = null,
    ): Member = Member(
        id = MemberId(serverId, userId),
        nickname = null,
        pronouns = null,
        avatar = null,
        roleIds = roleIds,
        timeout = timeout,
        joinedAt = null,
    )

    fun channel(
        id: String = CHANNEL_ID,
        type: String = "TextChannel",
        serverId: String? = SERVER_ID,
        ownerId: String? = null,
        permissions: Long? = null,
        defaultPermissions: PermissionOverride? = null,
        rolePermissions: Map<String, PermissionOverride> = emptyMap(),
    ): Channel = Channel(
        id = id,
        type = type,
        name = "Channel $id",
        description = null,
        serverId = serverId,
        recipientIds = emptyList(),
        lastMessageId = null,
        ownerId = ownerId,
        permissions = permissions,
        defaultPermissions = defaultPermissions,
        rolePermissions = rolePermissions,
        slowmodeSeconds = null,
        nsfw = false,
    )

    fun snapshot(
        currentUser: User = user(),
        users: Map<String, User> = emptyMap(),
        servers: Map<String, Server> = mapOf(SERVER_ID to server()),
        channels: Map<String, Channel> = mapOf(CHANNEL_ID to channel()),
        members: Map<MemberId, Member> = mapOf(
            MemberId(SERVER_ID, currentUser.id) to member(userId = currentUser.id),
        ),
    ): GatewaySnapshot = GatewaySnapshot(
        currentUser = currentUser,
        users = users,
        servers = servers,
        channels = channels,
        members = members,
        unreads = emptyMap(),
        voiceStates = emptyMap(),
    )
}

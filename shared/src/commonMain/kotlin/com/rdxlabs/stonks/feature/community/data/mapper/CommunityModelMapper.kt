package com.rdxlabs.stonks.feature.community.data.mapper

import com.rdxlabs.stonks.feature.community.data.dto.*
import com.rdxlabs.stonks.feature.community.domain.model.CommunityInvite
import com.rdxlabs.stonks.feature.community.domain.model.InviteJoinResult
import com.rdxlabs.stonks.feature.community.domain.model.MemberDirectory
import com.rdxlabs.stonks.feature.community.domain.model.MemberDirectoryEntry
import com.rdxlabs.stonks.feature.community.domain.model.ResolvedInvite
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreationResult
import com.rdxlabs.stonks.feature.gateway.domain.model.Category
import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.FileReference
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.gateway.domain.model.UserStatus
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object CommunityModelMapper {
    fun server(dto: ServerDto): Server = Server(
        id = dto.id,
        name = dto.name,
        description = dto.description,
        icon = dto.icon?.let(::file),
        banner = dto.banner?.let(::file),
        ownerId = dto.owner,
        channelIds = dto.channels,
        categories = dto.categories.orEmpty().map(::category),
        defaultPermissions = dto.defaultPermissions,
        roles = dto.roles.mapValues { (id, role) -> role(id, role) },
    )

    fun channel(dto: ChannelDto): Channel = Channel(
        id = dto.id,
        type = dto.type,
        name = dto.name,
        description = dto.description,
        serverId = dto.server,
        recipientIds = dto.recipients,
        lastMessageId = dto.lastMessageId,
        ownerId = dto.owner,
        permissions = dto.permissions,
        defaultPermissions = dto.defaultPermissions?.let(::permissions),
        rolePermissions = dto.rolePermissions.mapValues { permissions(it.value) },
        slowmodeSeconds = dto.slowmode,
        nsfw = dto.nsfw,
        voice = dto.type == "VoiceChannel" || dto.voice != null,
    )

    fun user(dto: UserDto): User = User(
        id = dto.id,
        username = dto.username,
        discriminator = dto.discriminator,
        displayName = dto.displayName,
        pronouns = dto.pronouns,
        avatar = dto.avatar?.let(::file),
        status = dto.status?.let { UserStatus(it.text, it.presence) },
        online = dto.online,
        privileged = dto.privileged,
        relationship = dto.relationship,
        botOwnerId = runCatching {
            dto.bot?.jsonObject?.get("owner")?.jsonPrimitive?.contentOrNull
        }.getOrNull(),
    )

    fun member(dto: MemberDto): Member = Member(
        id = MemberId(dto.id.server, dto.id.user),
        nickname = dto.nickname,
        pronouns = dto.pronouns,
        avatar = dto.avatar?.let(::file),
        roleIds = dto.roles,
        timeout = dto.timeout,
        joinedAt = dto.joinedAt,
    )

    fun category(dto: CategoryDto): Category = Category(dto.id, dto.title, dto.channels)

    fun permissions(dto: PermissionOverrideDto): PermissionOverride = PermissionOverride(dto.a, dto.d)

    fun file(dto: FileReferenceDto): FileReference = FileReference(dto.id, dto.tag, dto.contentType)

    fun role(id: String, dto: RoleDto): Role = Role(
        id = id,
        name = dto.name,
        rank = dto.rank,
        colour = dto.colour,
        hoist = dto.hoist,
        icon = dto.icon?.let(::file),
        permissions = permissions(dto.permissions),
    )

    fun memberDirectory(dto: MemberDirectoryDto): MemberDirectory {
        val usersById = dto.users.associateBy(UserDto::id)
        return MemberDirectory(
            entries = dto.members.map { memberDto ->
                val userDto = requireNotNull(usersById[memberDto.id.user]) {
                    "Member directory did not contain user ${memberDto.id.user}"
                }
                MemberDirectoryEntry(member(memberDto), user(userDto))
            },
        )
    }

    fun resolvedInvite(dto: InvitePreviewDto, requestedCode: String): ResolvedInvite {
        val code = dto.code ?: requestedCode
        val serverId = dto.serverId
        return if (serverId == null) {
            ResolvedInvite.Group(
                code = code,
                channelId = requireNotNull(dto.channelId) { "Group invite did not contain a channel ID" },
                channelName = requireNotNull(dto.channelName) { "Group invite did not contain a channel name" },
                channelDescription = dto.channelDescription,
                creatorName = requireNotNull(dto.userName) { "Group invite did not contain a creator name" },
                creatorAvatar = dto.userAvatar?.let(::file),
            )
        } else {
            ResolvedInvite.Server(
                code = code,
                serverId = serverId,
                serverName = requireNotNull(dto.serverName) { "Invite response did not contain a server name" },
                serverIcon = dto.serverIcon?.let(::file),
                serverBanner = dto.serverBanner?.let(::file),
                channelId = dto.channelId,
                channelName = dto.channelName,
                channelDescription = dto.channelDescription,
                creatorName = dto.userName,
                creatorAvatar = dto.userAvatar?.let(::file),
                memberCount = dto.memberCount ?: 0,
            )
        }
    }

    fun invite(dto: InviteDto): CommunityInvite = CommunityInvite(
        code = dto.code,
        serverId = dto.serverId,
        channelId = dto.channelId,
        creatorId = dto.creatorId,
        maximumUses = dto.maximumUses,
        uses = dto.uses,
        expiresAt = dto.expiresAt,
    )

    fun invites(dto: InviteListDto): List<CommunityInvite> = dto.invites.map(::invite)

    fun invites(dtos: List<InviteDto>): List<CommunityInvite> = dtos.map(::invite)

    fun joinedInvite(dto: JoinedInviteDto): InviteJoinResult.ServerCommunity =
        InviteJoinResult.ServerCommunity(
            server = server(dto.server),
            channels = dto.channels.map(::channel),
        )

    fun createdRole(dto: CreatedRoleDto): RoleCreationResult {
        val roleId = dto.resolvedId()
        return RoleCreationResult(
            roleId = roleId,
            role = role(roleId, dto.resolvedRole()),
        )
    }
}

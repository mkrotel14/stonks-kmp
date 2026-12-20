package com.rdxlabs.stonks.feature.gateway.data.mapper

import com.rdxlabs.stonks.feature.gateway.data.dto.*
import com.rdxlabs.stonks.feature.gateway.domain.model.*
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object GatewayModelMapper {
    fun snapshot(currentUser: UserDto, ready: ReadyPayloadDto): GatewaySnapshot {
        val users = ready.users.map(::user).associateBy(User::id)
        return GatewaySnapshot(
            currentUser = user(currentUser).copy(online = true, autoAway = users[currentUser.id]?.autoAway ?: false),
            users = users,
            servers = ready.servers.map(::server).associateBy(Server::id),
            channels = ready.channels.map(::channel).associateBy(Channel::id),
            members = ready.members.map(::member).associateBy(Member::id),
            unreads = ready.unreads.map(::unread).associateBy(UnreadState::id),
            voiceStates = ready.voiceStates.map(::voiceState).associateBy(VoiceState::channelId),
        )
    }

    fun user(dto: UserDto): User = User(
        id = dto.id,
        username = dto.username,
        discriminator = dto.discriminator,
        displayName = dto.displayName,
        pronouns = dto.pronouns,
        avatar = dto.avatar?.let(::file),
        status = dto.status?.let(::userStatus),
        online = dto.online,
        privileged = dto.privileged,
        relationship = dto.relationship,
        botOwnerId = runCatching { dto.bot?.jsonObject?.get("owner")?.jsonPrimitive?.contentOrNull }.getOrNull(),
        autoAway = dto.autoAway,
    )

    fun userStatus(dto: UserStatusDto): UserStatus = UserStatus(dto.text, dto.presence)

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
        roles = dto.roles.map { (id, role) -> id to role(id, role) }.toMap(),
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

    fun member(dto: MemberDto): Member = Member(
        id = MemberId(dto.id.server, dto.id.user),
        nickname = dto.nickname,
        pronouns = dto.pronouns,
        avatar = dto.avatar?.let(::file),
        roleIds = dto.roles,
        timeout = dto.timeout,
        joinedAt = dto.joinedAt,
    )

    fun voiceParticipant(dto: VoiceParticipantDto): VoiceParticipant = VoiceParticipant(
        userId = dto.id,
        joinedAt = dto.joinedAt?.content.orEmpty(),
        receiving = dto.receiving,
        publishing = dto.publishing,
        screensharing = dto.screensharing,
        camera = dto.camera,
    )

    fun voiceParticipantPatch(dto: VoiceParticipantPatchDto): VoiceParticipantPatch = VoiceParticipantPatch(
        userId = dto.id,
        joinedAt = dto.joinedAt?.content,
        receiving = dto.receiving,
        publishing = dto.publishing,
        screensharing = dto.screensharing,
        camera = dto.camera,
    )

    fun voiceState(dto: VoiceStateDto): VoiceState = VoiceState(
        channelId = dto.id,
        participants = dto.participants.map(::voiceParticipant).associateBy(VoiceParticipant::userId),
    )

    fun role(id: String, dto: RoleDto): Role = Role(
        id = id,
        name = dto.name,
        rank = dto.rank,
        colour = dto.colour,
        hoist = dto.hoist,
        icon = dto.icon?.let(::file),
        permissions = permissions(dto.permissions),
    )

    private fun file(dto: FileReferenceDto): FileReference = FileReference(dto.id, dto.tag, dto.contentType)
    private fun category(dto: CategoryDto): Category = Category(dto.id, dto.title, dto.channels)
    private fun permissions(dto: PermissionOverrideDto): PermissionOverride = PermissionOverride(dto.a, dto.d)
    private fun unread(dto: UnreadStateDto): UnreadState = UnreadState(
        UnreadId(dto.id.channel, dto.id.user), dto.lastId, dto.mentions,
    )
}

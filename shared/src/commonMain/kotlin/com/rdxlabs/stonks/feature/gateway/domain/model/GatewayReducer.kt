package com.rdxlabs.stonks.feature.gateway.domain.model

public object GatewayReducer {
    public fun reduce(state: GatewaySnapshot, event: GatewayEvent): GatewaySnapshot {
        val next = when (event) {
            is GatewayEvent.MessageCreated -> state.copy(
                channels = state.channels.update(event.message.channelId) {
                    copy(lastMessageId = event.message.id)
                },
            )

            is GatewayEvent.ChannelAcknowledged -> state.copy(
                unreads = state.unreads.update(UnreadId(event.channelId, event.userId)) {
                    copy(lastMessageId = event.messageId, mentionIds = emptyList())
                },
            )

            is GatewayEvent.TypingStarted -> state.copy(
                typingUsers = state.typingUsers + (event.channelId to (state.typingUsers[event.channelId].orEmpty() + event.userId)),
            )

            is GatewayEvent.TypingStopped -> state.copy(
                typingUsers = state.typingUsers + (event.channelId to (state.typingUsers[event.channelId].orEmpty() - event.userId)),
            )

            is GatewayEvent.ChannelCreated -> state.copy(
                channels = state.channels + (event.channel.id to event.channel),
                servers = event.channel.serverId?.let { serverId ->
                    state.servers.update(serverId) { copy(channelIds = (channelIds + event.channel.id).distinct()) }
                } ?: state.servers,
            )

            is GatewayEvent.ChannelUpdated -> state.copy(channels = state.channels.update(event.channelId) { apply(event.patch) })
            is GatewayEvent.ChannelDeleted -> state.copy(
                channels = state.channels - event.channelId,
                servers = state.servers.mapValues { (_, server) ->
                    server.copy(
                        channelIds = server.channelIds - event.channelId,
                        categories = server.categories.map { category ->
                            category.copy(channelIds = category.channelIds - event.channelId)
                        },
                    )
                },
                unreads = state.unreads.filterKeys { it.channelId != event.channelId },
                voiceStates = state.voiceStates - event.channelId,
                typingUsers = state.typingUsers - event.channelId,
            )

            is GatewayEvent.GroupRecipientAdded -> state.copy(
                channels = state.channels.update(event.channelId) { copy(recipientIds = (recipientIds + event.userId).distinct()) },
            )

            is GatewayEvent.GroupRecipientRemoved -> state.copy(
                channels = state.channels.update(event.channelId) { copy(recipientIds = recipientIds - event.userId) },
            )

            is GatewayEvent.ServerCreated -> state.copy(
                servers = state.servers + (event.server.id to event.server),
                channels = state.channels + event.channels.associateBy(Channel::id),
            )

            is GatewayEvent.ServerUpdated -> state.copy(servers = state.servers.update(event.serverId) { apply(event.patch) })
            is GatewayEvent.ServerDeleted -> {
                val deletedChannelIds = state.channels.values
                    .filter { it.serverId == event.serverId }
                    .mapTo(mutableSetOf(), Channel::id)
                state.copy(
                    servers = state.servers - event.serverId,
                    channels = state.channels.filterValues { it.serverId != event.serverId },
                    members = state.members.filterKeys { it.serverId != event.serverId },
                    unreads = state.unreads.filterKeys { it.channelId !in deletedChannelIds },
                    voiceStates = state.voiceStates - deletedChannelIds,
                    typingUsers = state.typingUsers - deletedChannelIds,
                )
            }

            is GatewayEvent.RoleUpdated -> state.copy(
                servers = state.servers.update(event.serverId) { copy(roles = roles + (event.role.id to event.role)) },
            )

            is GatewayEvent.RoleDeleted -> state.copy(
                servers = state.servers.update(event.serverId) { copy(roles = roles - event.roleId) },
                members = state.members.mapValues { (memberId, member) ->
                    if (memberId.serverId == event.serverId) member.copy(roleIds = member.roleIds - event.roleId) else member
                },
            )

            is GatewayEvent.UserUpdated -> {
                val isCurrentUser = state.currentUser.id == event.userId
                val patch = event.patch
                val directoryPresencePatches = if (!isCurrentUser && event.userId !in state.users &&
                    (patch.autoAway != null || patch.online != null)
                ) {
                    // Server presence events can describe members found only in the REST directory.
                    val previous = state.directoryPresencePatches[event.userId]
                    state.directoryPresencePatches + (event.userId to UserPatch(
                        online = patch.online ?: previous?.online,
                        autoAway = patch.autoAway ?: previous?.autoAway,
                    ))
                } else state.directoryPresencePatches
                state.copy(
                    currentUser = if (isCurrentUser) state.currentUser.apply(patch) else state.currentUser,
                    users = state.users.update(event.userId) { apply(patch) },
                    directoryPresencePatches = directoryPresencePatches,
                )
            }

            is GatewayEvent.MemberJoined -> state.copy(
                users = event.user?.let { state.users + (it.id to it) } ?: state.users,
                members = state.members + (event.member.id to event.member),
                directoryPresencePatches = event.user?.let { state.directoryPresencePatches - it.id }
                    ?: state.directoryPresencePatches,
            )

            is GatewayEvent.MemberUpdated -> state.copy(members = state.members.update(event.memberId) { apply(event.patch) })
            is GatewayEvent.MemberLeft -> state.copy(members = state.members - MemberId(event.serverId, event.userId))
            is GatewayEvent.UserPlatformWiped -> state.copy(
                users = state.users - event.userId,
                members = state.members.filterKeys { it.userId != event.userId },
                directoryPresencePatches = state.directoryPresencePatches - event.userId,
            )

            is GatewayEvent.VoiceChannelJoined -> state.copy(
                voiceStates = run {
                    val existing = state.voiceStates[event.channelId]
                        ?: VoiceState(event.channelId, emptyMap())
                    state.voiceStates + (event.channelId to existing.copy(
                        participants = existing.participants + (event.participant.userId to event.participant),
                    ))
                },
            )

            is GatewayEvent.VoiceChannelLeft -> state.copy(
                voiceStates = state.voiceStates.update(event.channelId) { copy(participants = participants - event.userId) },
            )

            is GatewayEvent.VoiceChannelMoved -> state.copy(
                voiceStates = state.voiceStates
                    .update(event.fromChannelId) { copy(participants = participants - event.userId) }
                    .update(event.toChannelId) { copy(participants = participants + (event.userId to event.participant)) },
            )

            is GatewayEvent.VoiceParticipantUpdated -> state.copy(
                voiceStates = state.voiceStates.update(event.channelId) {
                    val existing = participants[event.patch.userId]
                        ?: VoiceParticipant(event.patch.userId, "", false, false, false, false)
                    copy(participants = participants + (event.patch.userId to existing.apply(event.patch)))
                },
            )

            is GatewayEvent.MessageUpdated,
            is GatewayEvent.MessageDeleted,
            is GatewayEvent.MessageAppended,
            is GatewayEvent.ReactionAdded,
            is GatewayEvent.ReactionRemoved,
            is GatewayEvent.ReactionCleared -> state
        }
        return next.copy(sequence = state.sequence + 1)
    }
}

private inline fun <K, V> Map<K, V>.update(key: K, transform: V.() -> V): Map<K, V> =
    this[key]?.let { this + (key to transform(it)) } ?: this

private fun User.apply(patch: UserPatch): User = copy(
    username = patch.username ?: username,
    displayName = if ("display_name" in patch.clearedFields) null else patch.displayName ?: displayName,
    status = (patch.status ?: status).let { updated ->
        val clear = patch.clearedFields
        when {
            "status" in clear || "Status" in clear -> null
            "StatusText" in clear && "StatusPresence" in clear -> null
            "StatusText" in clear -> updated?.copy(text = null)
            "StatusPresence" in clear -> updated?.copy(presence = null)
            else -> updated
        }
    },
    online = patch.online ?: online,
    autoAway = patch.autoAway ?: autoAway,
    relationship = if ("relationship" in patch.clearedFields) null else patch.relationship ?: relationship,
)

private fun Channel.apply(patch: ChannelPatch): Channel = copy(
    name = if ("name" in patch.clearedFields) null else patch.name ?: name,
    description = if ("description" in patch.clearedFields) null else patch.description ?: description,
    lastMessageId = if ("last_message_id" in patch.clearedFields) null else patch.lastMessageId ?: lastMessageId,
    ownerId = if ("owner" in patch.clearedFields) null else patch.ownerId ?: ownerId,
    nsfw = patch.nsfw ?: nsfw,
    defaultPermissions = patch.defaultPermissions ?: defaultPermissions,
    rolePermissions = patch.rolePermissions ?: rolePermissions,
)

private fun Server.apply(patch: ServerPatch): Server = copy(
    name = patch.name ?: name,
    description = if ("description" in patch.clearedFields) null else patch.description ?: description,
    ownerId = patch.ownerId ?: ownerId,
    channelIds = patch.channelIds ?: channelIds,
    categories = patch.categories ?: categories,
)

private fun Member.apply(patch: MemberPatch): Member = copy(
    nickname = if ("nickname" in patch.clearedFields) null else patch.nickname ?: nickname,
    pronouns = if ("pronouns" in patch.clearedFields) null else patch.pronouns ?: pronouns,
    roleIds = patch.roleIds ?: roleIds,
    timeout = if ("timeout" in patch.clearedFields) null else patch.timeout ?: timeout,
)

private fun VoiceParticipant.apply(patch: VoiceParticipantPatch): VoiceParticipant = copy(
    joinedAt = patch.joinedAt ?: joinedAt,
    receiving = patch.receiving ?: receiving,
    publishing = patch.publishing ?: publishing,
    screensharing = patch.screensharing ?: screensharing,
    camera = patch.camera ?: camera,
)

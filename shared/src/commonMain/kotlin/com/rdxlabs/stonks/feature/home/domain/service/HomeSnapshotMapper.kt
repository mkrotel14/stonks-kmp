package com.rdxlabs.stonks.feature.home.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.UnreadId
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.home.domain.model.HomeChannelData
import com.rdxlabs.stonks.feature.home.domain.model.HomeFriendData
import com.rdxlabs.stonks.feature.home.domain.model.HomeServerData
import com.rdxlabs.stonks.feature.home.domain.model.HomeSnapshotData

internal fun GatewaySnapshot.toHomeSnapshot(): HomeSnapshotData = HomeSnapshotData(
    currentUserId = currentUser.id,
    currentUserName = currentUser.label,
    directMessages = channels.values
        .asSequence()
        .filter { it.serverId == null }
        .mapNotNull { channel ->
            val name = when (channel.type) {
                DIRECT_MESSAGE -> {
                    val recipientId = channel.recipientIds.firstOrNull { it != currentUser.id }
                    recipientId?.let { users[it]?.label } ?: "Unknown user"
                }
                "Group" -> channel.name?.takeIf(String::isNotBlank) ?: "Group chat"
                "SavedMessages" -> "Saved Messages"
                else -> return@mapNotNull null
            }
            toHomeChannel(channel, name)
        }
        .sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
        .toList(),
    servers = servers.values
        .map { server ->
            // Preserve category order, then the uncategorized channels in server order.
            val channelIds = server.channelIds.toSet()
            val orderedIds = (server.categories.flatMap { it.channelIds }.filter { it in channelIds } +
                server.channelIds).distinct()
            HomeServerData(
                id = server.id,
                name = server.name,
                channels = orderedIds.mapNotNull { id ->
                    val channel = channels[id] ?: return@mapNotNull null
                    if (channel.serverId != server.id || (channel.type != "TextChannel" && channel.type != "VoiceChannel")) {
                        return@mapNotNull null
                    }
                    toHomeChannel(channel, channel.name?.takeIf(String::isNotBlank) ?: "Channel")
                },
            )
        }
        .sortedWith(compareBy({ it.name.lowercase() }, { it.id })),
    friends = toHomeFriends(),
)

private fun GatewaySnapshot.toHomeFriends(): List<HomeFriendData> {
    val existingConversations = channels.values.asSequence().mapNotNull { channel ->
        val recipients = channel.recipientIds
        if (channel.type != DIRECT_MESSAGE || channel.serverId != null ||
            recipients.size != 2 || currentUser.id !in recipients
        ) return@mapNotNull null
        recipients.firstOrNull { it != currentUser.id }?.let { it to channel.id }
    }.toMap()

    return users.values.asSequence()
        .filter { it.id != currentUser.id && it.relationship == "Friend" }
        .map { HomeFriendData(id = it.id, name = it.label, conversationId = existingConversations[it.id]) }
        .sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
        .toList()
}

private fun GatewaySnapshot.toHomeChannel(channel: Channel, name: String): HomeChannelData = HomeChannelData(
    id = channel.id,
    name = name,
    serverId = channel.serverId,
    isVoice = channel.voice || channel.type == "VoiceChannel",
    supportsMessaging = channel.type != "VoiceChannel",
    lastMessageId = channel.lastMessageId,
    mentionCount = unreads[UnreadId(channel.id, currentUser.id)]?.mentionIds?.size ?: 0,
)

private val User.label: String get() = displayName?.takeIf(String::isNotBlank) ?: username

private const val DIRECT_MESSAGE = "DirectMessage"

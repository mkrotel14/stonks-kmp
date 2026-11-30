package com.rdxlabs.stonks.android.home.model

import com.rdxlabs.stonks.feature.community.domain.model.MemberDirectory
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.Category
import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.UnreadId

data class UiServer(
    val id: String,
    val name: String,
    val memberCount: Int?,
    val channelCount: Int,
    val iconUrl: String? = null,
    val description: String? = null,
    val ownerId: String? = null,
)

data class UiChannel(
    val id: String,
    val name: String,
    val voice: Boolean = false,
    val description: String? = null,
    val nsfw: Boolean = false,
)

data class UiChannelCategory(
    val id: String,
    val title: String,
    val channels: List<UiChannel>,
)

/** Voice occupant shown under a voice channel in the channels sheet. */
data class UiVoiceParticipant(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val speaking: Boolean = false,
)

data class UiMember(
    val id: String,
    val name: String,
    val online: Boolean,
    val bot: Boolean = false,
    val avatarUrl: String? = null,
    val presence: String? = null,
)

data class UiMemberGroup(
    val id: String,
    val title: String,
    val members: List<UiMember>,
)

data class UiConversation(
    val id: String,
    val name: String,
    val lastMessage: String,
    val timestamp: String,
    val unreadCount: Int = 0,
    val pinned: Boolean = false,
    val bot: Boolean = false,
    val savedNotes: Boolean = false,
    val avatarUrl: String? = null,
)

data class UiFriend(
    val id: String,
    val name: String,
    val status: String,
    val online: Boolean,
    val avatarUrl: String? = null,
    val presence: String? = null,
)

data class UiChatMessage(
    val id: String,
    val authorId: String,
    val authorName: String,
    val pronouns: String?,
    val text: String,
    val timestampLabel: String,
    val timestampMs: Long,
    val mine: Boolean,
    val pinned: Boolean = false,
    val replyToId: String? = null,
    val replyToAuthor: String? = null,
    val replyToSnippet: String? = null,
    val reactions: List<UiReaction> = emptyList(),
    val authorAvatarUrl: String? = null,
    val attachments: List<UiAttachment> = emptyList(),
    val embeds: List<UiEmbed> = emptyList(),
)

/** Aggregated reaction chip on a message. */
data class UiReaction(
    val emoji: String,
    val count: Int,
    val mine: Boolean,
)

data class UiAttachment(
    val url: String,
    val filename: String,
    val contentType: String,
    val image: Boolean,
    val video: Boolean,
    val width: Long?,
    val height: Long?,
    val audio: Boolean = false,
    val sizeBytes: Long = 0L,
)

data class UiEmbed(
    val url: String?,
    val siteName: String?,
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val videoUrl: String? = null,
    val youTubeId: String? = null,
)

data class UiProfile(
    val displayName: String,
    val username: String,
    val pronouns: String,
    val status: String,
    val presence: String,
    val about: String,
    val avatarUrl: String? = null,
)

private const val TYPE_TEXT = "TextChannel"
private const val TYPE_VOICE = "VoiceChannel"
private const val TYPE_DM = "DirectMessage"
private const val TYPE_GROUP = "Group"
private const val TYPE_SAVED = "SavedMessages"

/** Maps the live gateway snapshot into the shapes the home UI consumes. */
object HomeUiMapper {

    fun servers(
        snapshot: GatewaySnapshot,
        deployment: Deployment,
        memberCounts: Map<String, Int> = emptyMap(),
    ): List<UiServer> =
        snapshot.servers.values
            .map { server ->
                UiServer(
                    id = server.id,
                    name = server.name,
                    memberCount = memberCounts[server.id],
                    channelCount = server.channelIds.size,
                    iconUrl = MediaUrls.serverIcon(deployment, server.icon),
                    description = server.description,
                    ownerId = server.ownerId,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun channels(snapshot: GatewaySnapshot, serverId: String): List<UiChannelCategory> {
        val server = snapshot.servers[serverId] ?: return emptyList()
        val serverChannels = server.channelIds
            .mapNotNull { snapshot.channels[it] }
            .filter { it.type == TYPE_TEXT || it.type == TYPE_VOICE }
        val byId = serverChannels.associateBy { it.id }

        fun Channel.toUi() = UiChannel(
            id = id,
            name = name ?: "channel",
            voice = voice || type == TYPE_VOICE,
            description = description,
            nsfw = nsfw,
        )

        val categorized = server.categories.map { category: Category ->
            UiChannelCategory(
                id = category.id,
                title = category.title,
                channels = category.channelIds.mapNotNull { byId[it]?.toUi() },
            )
        }
        val categorizedIds = server.categories.flatMap { it.channelIds }.toSet()
        val uncategorized = serverChannels
            .filterNot { it.id in categorizedIds }
            .map { it.toUi() }
        return if (uncategorized.isEmpty()) {
            categorized
        } else {
            categorized + UiChannelCategory("uncategorized-$serverId", "Channels", uncategorized)
        }
    }

    fun firstTextChannel(snapshot: GatewaySnapshot, serverId: String): UiChannel? =
        channels(snapshot, serverId).firstNotNullOfOrNull { category ->
            category.channels.firstOrNull { !it.voice }
        }

    fun members(
        snapshot: GatewaySnapshot,
        deployment: Deployment,
        serverId: String,
    ): List<UiMemberGroup> {
        val server = snapshot.servers[serverId] ?: return emptyList()
        val serverMembers = snapshot.members
            .filterKeys { it.serverId == serverId }
            .values
            .mapNotNull { member ->
                val user = snapshot.users[member.id.userId] ?: return@mapNotNull null
                val topRole = member.roleIds
                    .mapNotNull { server.roles[it] }
                    .filter { it.hoist }
                    .minByOrNull { it.rank ?: Long.MAX_VALUE }
                Triple(
                    topRole?.name ?: "Members",
                    topRole?.id ?: "members",
                    UiMember(
                        id = user.id,
                        name = member.nickname ?: user.displayName ?: user.username,
                        online = user.online,
                        presence = user.status?.presence,
                        bot = user.botOwnerId != null,
                        avatarUrl = MediaUrls.avatar(
                            deployment,
                            user.id,
                            member.avatar ?: user.avatar,
                        ),
                    ),
                )
            }
        return serverMembers
            .groupBy { it.second to it.first }
            .map { (group, entries) ->
                UiMemberGroup(
                    id = group.first,
                    title = group.second,
                    members = entries.map { it.third }.sortedBy { it.name.lowercase() },
                )
            }
            .sortedBy { it.title }
    }

    /**
     * Full member list from the REST member directory. Online members are
     * grouped under their top hoisted role; everyone else lands in "Offline".
     */
    fun membersFromDirectory(
        snapshot: GatewaySnapshot,
        deployment: Deployment,
        serverId: String,
        directory: MemberDirectory,
    ): List<UiMemberGroup> {
        val server = snapshot.servers[serverId] ?: return emptyList()

        data class Entry(
            val groupId: String,
            val groupTitle: String,
            val groupRank: Long,
            val member: UiMember,
        )

        val entries = directory.entries.map { entry ->
            val topRole = entry.member.roleIds
                .mapNotNull { server.roles[it] }
                .filter { it.hoist }
                .minByOrNull { it.rank ?: Long.MAX_VALUE }
            val online = entry.user.online
            Entry(
                groupId = if (online) topRole?.id ?: "members" else "offline",
                groupTitle = if (online) topRole?.name ?: "Members" else "Offline",
                groupRank = if (online) topRole?.rank ?: (Long.MAX_VALUE - 1) else Long.MAX_VALUE,
                member = UiMember(
                    id = entry.user.id,
                    name = entry.member.nickname
                        ?: entry.user.displayName
                        ?: entry.user.username,
                    online = online,
                    presence = entry.user.status?.presence,
                    bot = entry.user.botOwnerId != null,
                    avatarUrl = MediaUrls.avatar(
                        deployment,
                        entry.user.id,
                        entry.member.avatar ?: entry.user.avatar,
                    ),
                ),
            )
        }
        return entries
            .groupBy { Triple(it.groupId, it.groupTitle, it.groupRank) }
            .map { (group, members) ->
                UiMemberGroup(
                    id = group.first,
                    title = group.second,
                    members = members.map { it.member }.sortedBy { it.name.lowercase() },
                ) to group.third
            }
            .sortedBy { it.second }
            .map { it.first }
    }

    fun conversations(snapshot: GatewaySnapshot, deployment: Deployment): List<UiConversation> {
        val currentUserId = snapshot.currentUser.id
        return snapshot.channels.values
            .filter { it.type == TYPE_DM || it.type == TYPE_GROUP }
            .map { channel ->
                val recipientId = channel.recipientIds.firstOrNull { it != currentUserId }
                    ?: channel.recipientIds.firstOrNull()
                val recipient = recipientId?.let { snapshot.users[it] }
                val name = when (channel.type) {
                    TYPE_GROUP -> channel.name ?: "Group chat"
                    else -> recipient?.displayName ?: recipient?.username ?: "Unknown user"
                }
                val unread = snapshot.unreads[UnreadId(channel.id, currentUserId)]
                UiConversation(
                    id = channel.id,
                    name = name,
                    lastMessage = "",
                    timestamp = "",
                    unreadCount = unread?.mentionIds?.size ?: 0,
                    pinned = false,
                    bot = recipient?.botOwnerId != null,
                    avatarUrl = recipient?.let { MediaUrls.avatar(deployment, it.id, it.avatar) },
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun friends(snapshot: GatewaySnapshot, deployment: Deployment): List<UiFriend> =
        snapshot.users.values
            .filter { it.relationship == "Friend" }
            .map { user ->
                UiFriend(
                    id = user.id,
                    name = user.displayName ?: user.username,
                    status = user.status?.text
                        ?: user.status?.presence
                        ?: if (user.online) "Online" else "Offline",
                    online = user.online,
                    presence = user.status?.presence,
                    avatarUrl = MediaUrls.avatar(deployment, user.id, user.avatar),
                )
            }
            .sortedBy { it.name.lowercase() }

    fun profile(snapshot: GatewaySnapshot, deployment: Deployment): UiProfile {
        val user = snapshot.currentUser
        return UiProfile(
            displayName = user.displayName ?: user.username,
            username = user.discriminator?.let { "${user.username}#$it" } ?: user.username,
            pronouns = user.pronouns.orEmpty(),
            status = user.status?.text.orEmpty(),
            presence = user.status?.presence ?: if (user.online) "Online" else "Offline",
            about = "",
            avatarUrl = MediaUrls.avatar(deployment, user.id, user.avatar),
        )
    }
}

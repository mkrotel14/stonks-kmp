package com.rdxlabs.stonks.feature.notification.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAttachment
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAuthor
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSystemEvent
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageWebhook
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationEvaluationInput
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationIntent
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSuppressionReason
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal object NotificationFixtures {
    const val NOW: Long = 1_700_000_000_000L
    const val CURRENT_USER_ID: String = "01ARZ3NDEKTSV4RRFFQ69G5FAV"
    const val AUTHOR_ID: String = "01ARZ3NDEKTSV4RRFFQ69G5FAW"
    const val ROLE_ID: String = "01ARZ3NDEKTSV4RRFFQ69G5FAX"
    const val OTHER_ROLE_ID: String = "01ARZ3NDEKTSV4RRFFQ69G5FAY"
    const val SERVER_ID: String = "server"
    const val CHANNEL_ID: String = "channel"

    fun user(
        id: String = CURRENT_USER_ID,
        username: String = "user-$id",
        displayName: String? = null,
        privileged: Boolean = false,
    ): User = User(
        id = id,
        username = username,
        discriminator = null,
        displayName = displayName,
        pronouns = null,
        avatar = null,
        status = null,
        online = true,
        privileged = privileged,
        relationship = null,
        botOwnerId = null,
    )

    fun role(id: String = ROLE_ID, name: String = "Traders"): Role = Role(
        id = id,
        name = name,
        rank = 1,
        colour = null,
        hoist = false,
        icon = null,
        permissions = PermissionOverride(allow = 0, deny = 0),
    )

    fun server(
        name: String = "Stonks",
        defaultPermissions: Long = Permission.VIEW_CHANNEL.mask,
        roles: Map<String, Role> = mapOf(ROLE_ID to role()),
    ): Server = Server(
        id = SERVER_ID,
        name = name,
        description = null,
        icon = null,
        banner = null,
        ownerId = "owner",
        channelIds = listOf(CHANNEL_ID),
        categories = emptyList(),
        defaultPermissions = defaultPermissions,
        roles = roles,
    )

    fun channel(
        id: String = CHANNEL_ID,
        name: String? = "general",
        serverId: String? = SERVER_ID,
        type: String = "TextChannel",
        recipientIds: List<String> = emptyList(),
    ): Channel = Channel(
        id = id,
        type = type,
        name = name,
        description = null,
        serverId = serverId,
        recipientIds = recipientIds,
        lastMessageId = null,
        ownerId = null,
        permissions = null,
        defaultPermissions = null,
        rolePermissions = emptyMap(),
        slowmodeSeconds = null,
        nsfw = false,
    )

    fun member(roleIds: List<String> = listOf(ROLE_ID)): Member = Member(
        id = MemberId(SERVER_ID, CURRENT_USER_ID),
        nickname = null,
        pronouns = null,
        avatar = null,
        roleIds = roleIds,
        timeout = null,
        joinedAt = null,
    )

    fun snapshot(
        currentUser: User = user(),
        server: Server? = server(),
        channel: Channel? = channel(),
        users: Map<String, User> = mapOf(AUTHOR_ID to user(AUTHOR_ID, username = "sender", displayName = "Sender")),
        member: Member? = member(),
    ): GatewaySnapshot = GatewaySnapshot(
        currentUser = currentUser,
        users = users,
        servers = server?.let { mapOf(it.id to it) }.orEmpty(),
        channels = channel?.let { mapOf(it.id to it) }.orEmpty(),
        members = member?.let { mapOf(it.id to it) }.orEmpty(),
        unreads = emptyMap(),
        voiceStates = emptyMap(),
    )

    fun message(
        authorId: String = AUTHOR_ID,
        content: String? = "Buy the dip",
        system: MessageSystemEvent? = null,
        attachments: List<MessageAttachment> = emptyList(),
        mentionedUserIds: List<String> = emptyList(),
        mentionedRoleIds: List<String> = emptyList(),
        flags: MessageFlags = MessageFlags(),
        masquerade: MessageMasquerade? = null,
        webhook: MessageWebhook? = null,
        authorDisplayName: String? = "Alice",
        authorUsername: String = "alice",
    ): Message = Message(
        id = "message",
        channelId = CHANNEL_ID,
        author = MessageAuthor(
            id = authorId,
            kind = MessageAuthor.Kind.USER,
            username = authorUsername,
            displayName = authorDisplayName,
        ),
        webhook = webhook,
        content = content,
        system = system,
        attachments = attachments,
        mentionedUserIds = mentionedUserIds,
        mentionedRoleIds = mentionedRoleIds,
        masquerade = masquerade,
        flags = flags,
    )

    fun attachment(): MessageAttachment = MessageAttachment(
        id = "file",
        tag = "attachments",
        filename = "chart.png",
        contentType = "image/png",
        sizeBytes = 1,
    )

    fun evaluate(
        message: Message = message(),
        snapshot: GatewaySnapshot = snapshot(),
        preferences: NotificationPreferences = NotificationPreferences(),
        now: Long = NOW,
    ): NotificationDecision = NotificationPolicy.evaluate(
        NotificationEvaluationInput(message, snapshot, preferences, now),
    )

    fun notify(decision: NotificationDecision): NotificationIntent =
        assertIs<NotificationDecision.Notify>(decision).intent

    fun assertSuppressed(reason: NotificationSuppressionReason, decision: NotificationDecision) {
        assertEquals(reason, assertIs<NotificationDecision.Suppress>(decision).reason)
    }
}

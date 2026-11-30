package com.rdxlabs.stonks.feature.notification.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSystemEvent
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationEvaluationInput
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationIntent
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationKind
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSoundCue
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSuppressionReason
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionClock
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelNotificationMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences

public object NotificationPolicy {
    public fun evaluate(input: NotificationEvaluationInput): NotificationDecision {
        val message = input.message
        val snapshot = input.snapshot
        val preferences = input.preferences

        if (!preferences.desktopNotifications) {
            return suppressed(NotificationSuppressionReason.DESKTOP_NOTIFICATIONS_DISABLED)
        }
        if (message.author.id == snapshot.currentUser.id) {
            return suppressed(NotificationSuppressionReason.SELF_AUTHORED)
        }
        val channel = snapshot.channels[message.channelId]
            ?: return suppressed(NotificationSuppressionReason.CHANNEL_NOT_FOUND)
        if (!canViewChannel(snapshot, channel.id, input.nowEpochMilliseconds)) {
            return suppressed(NotificationSuppressionReason.VIEW_CHANNEL_DENIED)
        }
        if (message.flags.suppressNotifications) {
            return suppressed(NotificationSuppressionReason.MESSAGE_SUPPRESSES_NOTIFICATIONS)
        }
        if (message.system is MessageSystemEvent.CallStarted) {
            return suppressed(NotificationSuppressionReason.CALL_STARTED)
        }
        if (isMuted(preferences, channel.id, input.nowEpochMilliseconds)) {
            return suppressed(NotificationSuppressionReason.CHANNEL_MUTED)
        }

        val mentioned = mentionsCurrentUser(message, channel, snapshot)
        when (effectiveMode(preferences, channel.id)) {
            ChannelNotificationMode.NONE -> return suppressed(NotificationSuppressionReason.CHANNEL_MODE_NONE)
            ChannelNotificationMode.MENTION -> if (!mentioned) {
                return suppressed(NotificationSuppressionReason.MENTION_REQUIRED)
            }

            ChannelNotificationMode.ALL -> Unit
        }

        return NotificationDecision.Notify(buildIntent(message, channel, snapshot, preferences, mentioned))
    }

    private fun canViewChannel(snapshot: GatewaySnapshot, channelId: String, now: Long): Boolean {
        val engine = PermissionEngine(PermissionClock { now })
        return when (val evaluation = engine.evaluateChannel(snapshot, channelId)) {
            is PermissionEvaluation.Available -> evaluation.permissions.allows(Permission.VIEW_CHANNEL)
            is PermissionEvaluation.Unavailable -> false
        }
    }

    private fun isMuted(preferences: NotificationPreferences, channelId: String, now: Long): Boolean {
        val mute = preferences.channelMutes[channelId] ?: return false
        return mute.untilEpochMilliseconds == null || mute.untilEpochMilliseconds > now
    }

    private fun effectiveMode(preferences: NotificationPreferences, channelId: String): ChannelNotificationMode =
        preferences.channelNotificationModes[channelId]
            ?: if (preferences.mentionsOnly) ChannelNotificationMode.MENTION else ChannelNotificationMode.ALL

    private fun mentionsCurrentUser(message: Message, channel: Channel, snapshot: GatewaySnapshot): Boolean {
        val currentUserId = snapshot.currentUser.id
        if (currentUserId in message.mentionedUserIds) return true

        val serverId = channel.serverId
        if (serverId != null) {
            val roleIds = snapshot.members[MemberId(serverId, currentUserId)]?.roleIds.orEmpty()
            if (roleIds.any(message.mentionedRoleIds::contains)) return true
            val content = message.content ?: return false
            val visibleText = withoutEscapesAndClosedCodeSpans(content)
            return "@everyone" in visibleText || "@online" in visibleText
        }
        return false
    }

    private fun buildIntent(
        message: Message,
        channel: Channel,
        snapshot: GatewaySnapshot,
        preferences: NotificationPreferences,
        mentioned: Boolean,
    ): NotificationIntent {
        val sender = senderName(message, snapshot)
        val server = channel.serverId?.let(snapshot.servers::get)
        val content =
            message.content?.trim()?.takeIf(String::isNotEmpty)?.let { displayMentionText(it, server?.id, snapshot) }
                ?: if (message.attachments.isNotEmpty()) ATTACHMENT_FALLBACK else ACTIVITY_FALLBACK
        val title = if (server != null) "${server.name} · #${channelName(channel, snapshot)}" else sender
        val body = when {
            !preferences.showNotificationContent -> HIDDEN_CONTENT
            server != null -> "$sender: $content"
            else -> content
        }
        val kind = when {
            mentioned -> NotificationKind.MENTION
            channel.serverId == null -> NotificationKind.DIRECT_MESSAGE
            else -> NotificationKind.SERVER_MESSAGE
        }
        return NotificationIntent(
            messageId = message.id,
            channelId = channel.id,
            title = title.truncateScalars(TITLE_LIMIT),
            body = body.truncateScalars(BODY_LIMIT),
            kind = kind,
            soundCue = soundCue(preferences, kind),
        )
    }

    private fun senderName(message: Message, snapshot: GatewaySnapshot): String {
        message.masquerade?.name?.let { return it }
        message.webhook?.name?.let { return it }
        message.author.displayName.usefulSenderName()?.let { return it }
        message.author.username.usefulSenderName()?.let { return it }

        val snapshotUser = snapshot.users[message.author.id]
        snapshotUser?.displayName.usefulSenderName()?.let { return it }
        snapshotUser?.username.usefulSenderName()?.let { return it }
        return SOMEONE
    }

    private fun String?.usefulSenderName(): String? =
        this?.takeIf { it.isNotBlank() && it != UNKNOWN_USER }

    private fun soundCue(preferences: NotificationPreferences, kind: NotificationKind): NotificationSoundCue {
        if (!preferences.notificationSounds) return NotificationSoundCue.NONE
        val categoryEnabled = when (kind) {
            NotificationKind.MENTION -> preferences.mentionSounds
            NotificationKind.DIRECT_MESSAGE -> preferences.directMessageSounds
            NotificationKind.SERVER_MESSAGE -> preferences.serverMessageSounds
        }
        return if (categoryEnabled) NotificationSoundCue.MESSAGE else NotificationSoundCue.NONE
    }

    private fun channelName(channel: Channel, snapshot: GatewaySnapshot): String {
        channel.name?.takeIf(String::isNotEmpty)?.let { return it }
        if (channel.type == SAVED_MESSAGES) return SAVED_NOTES
        val names = channel.recipientIds
            .asSequence()
            .filterNot { it == snapshot.currentUser.id }
            .mapNotNull { userId -> snapshot.users[userId]?.let { it.displayName ?: it.username } }
            .toList()
        return names.joinToString().ifEmpty { DIRECT_MESSAGE }
    }

    private fun displayMentionText(content: String, serverId: String?, snapshot: GatewaySnapshot): String {
        val users = snapshot.users + (snapshot.currentUser.id to snapshot.currentUser)
        val withUsers = USER_MENTION.replace(content) { match ->
            val userId = match.groupValues[1]
            val user = users[userId]
            val nickname = serverId?.let { snapshot.members[MemberId(it, userId)]?.nickname }
            if (user == null) "@unknown-user" else "@${nickname ?: user.displayName ?: user.username}"
        }
        return ROLE_MENTION.replace(withUsers) { match ->
            val role = serverId?.let(snapshot.servers::get)?.roles?.get(match.groupValues[1])
            if (role == null) "@unknown-role" else "@${role.name}"
        }
    }

    private fun withoutEscapesAndClosedCodeSpans(value: String): String {
        val output = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            if (value[index] == '\\' && index + 1 < value.length) {
                index += 2
                continue
            }
            if (value[index] != '`') {
                output.append(value[index])
                index += 1
                continue
            }
            var markerSize = 1
            while (markerSize < 3 && index + markerSize < value.length && value[index + markerSize] == '`') {
                markerSize += 1
            }
            val marker = "`".repeat(markerSize)
            val close = value.indexOf(marker, startIndex = index + markerSize)
            if (close < 0) {
                output.append(marker)
                index += markerSize
            } else {
                index = close + markerSize
            }
        }
        return output.toString()
    }

    private fun String.truncateScalars(limit: Int): String {
        var scalarCount = 0
        var index = 0
        while (index < length && scalarCount < limit) {
            val width =
                if (this[index].isHighSurrogate() && index + 1 < length && this[index + 1].isLowSurrogate()) 2 else 1
            index += width
            scalarCount += 1
        }
        return if (index == length) this else substring(0, index)
    }

    private fun suppressed(reason: NotificationSuppressionReason): NotificationDecision =
        NotificationDecision.Suppress(reason)

    private const val TITLE_LIMIT: Int = 120
    private const val BODY_LIMIT: Int = 500
    private const val ATTACHMENT_FALLBACK: String = "Sent an attachment"
    private const val ACTIVITY_FALLBACK: String = "New activity"
    private const val HIDDEN_CONTENT: String = "New message received"
    private const val SAVED_MESSAGES: String = "SavedMessages"
    private const val SAVED_NOTES: String = "Saved Notes"
    private const val DIRECT_MESSAGE: String = "Direct message"
    private const val UNKNOWN_USER: String = "Unknown user"
    private const val SOMEONE: String = "Someone"
    private val USER_MENTION: Regex = Regex("<@([0-9A-HJKMNP-TV-Z]{26})>", RegexOption.IGNORE_CASE)
    private val ROLE_MENTION: Regex = Regex("<%([0-9A-HJKMNP-TV-Z]{26})>", RegexOption.IGNORE_CASE)
}

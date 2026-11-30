package com.rdxlabs.stonks.feature.notification.domain.service

import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.assertSuppressed
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.channel
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.evaluate
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.message
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.notify
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.server
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.snapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSystemEvent
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSuppressionReason
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelMute
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelNotificationMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class NotificationPolicySuppressionTest {
    @Test
    fun desktopNotificationsGateHasHighestPrecedence() {
        val decision = evaluate(
            message = message(authorId = CURRENT_USER_ID),
            snapshot = snapshot(channel = null),
            preferences = NotificationPreferences(desktopNotifications = false),
        )

        assertSuppressed(NotificationSuppressionReason.DESKTOP_NOTIFICATIONS_DISABLED, decision)
    }

    @Test
    fun selfAuthorPrecedesMissingChannel() {
        assertSuppressed(
            NotificationSuppressionReason.SELF_AUTHORED,
            evaluate(message = message(authorId = CURRENT_USER_ID), snapshot = snapshot(channel = null)),
        )
    }

    @Test
    fun missingChannelIsSuppressed() {
        assertSuppressed(NotificationSuppressionReason.CHANNEL_NOT_FOUND, evaluate(snapshot = snapshot(channel = null)))
    }

    @Test
    fun viewChannelPermissionIsRequiredAndPrecedesMessageFlags() {
        val hiddenServer = server(defaultPermissions = 0)
        val suppressedMessage = message(flags = MessageFlags().withSuppressNotifications(true))

        assertSuppressed(
            NotificationSuppressionReason.VIEW_CHANNEL_DENIED,
            evaluate(message = suppressedMessage, snapshot = snapshot(server = hiddenServer)),
        )
    }

    @Test
    fun unavailablePermissionContextFailsClosed() {
        assertSuppressed(
            NotificationSuppressionReason.VIEW_CHANNEL_DENIED,
            evaluate(snapshot = snapshot(server = null)),
        )
    }

    @Test
    fun messageSuppressFlagPrecedesCallAndMute() {
        val decision = evaluate(
            message = message(
                system = MessageSystemEvent.CallStarted(AUTHOR_ID),
                flags = MessageFlags().withSuppressNotifications(true),
            ),
            preferences = NotificationPreferences(channelMutes = mapOf(CHANNEL_ID to ChannelMute(null))),
        )

        assertSuppressed(NotificationSuppressionReason.MESSAGE_SUPPRESSES_NOTIFICATIONS, decision)
    }

    @Test
    fun callStartedIsSuppressedBeforeMuteOrModeChecks() {
        val decision = evaluate(
            message = message(system = MessageSystemEvent.CallStarted(AUTHOR_ID)),
            preferences = NotificationPreferences(
                channelMutes = mapOf(CHANNEL_ID to ChannelMute(null)),
                channelNotificationModes = mapOf(CHANNEL_ID to ChannelNotificationMode.NONE),
            ),
        )

        assertSuppressed(NotificationSuppressionReason.CALL_STARTED, decision)
    }

    @Test
    fun indefiniteAndFutureMutesAreActive() {
        assertSuppressed(
            NotificationSuppressionReason.CHANNEL_MUTED,
            evaluate(preferences = NotificationPreferences(channelMutes = mapOf(CHANNEL_ID to ChannelMute(null)))),
        )
        assertSuppressed(
            NotificationSuppressionReason.CHANNEL_MUTED,
            evaluate(preferences = NotificationPreferences(channelMutes = mapOf(CHANNEL_ID to ChannelMute(NOW + 1)))),
        )
    }

    @Test
    fun muteAtExactNowAndPastMuteAreExpired() {
        val atBoundary = evaluate(
            preferences = NotificationPreferences(channelMutes = mapOf(CHANNEL_ID to ChannelMute(NOW))),
        )
        val past = evaluate(
            preferences = NotificationPreferences(channelMutes = mapOf(CHANNEL_ID to ChannelMute(NOW - 1))),
        )

        assertIs<com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision.Notify>(atBoundary)
        assertIs<com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision.Notify>(past)
    }

    @Test
    fun channelNonePrecedesMentionRequirement() {
        val decision = evaluate(
            preferences = NotificationPreferences(
                mentionsOnly = true,
                channelNotificationModes = mapOf(CHANNEL_ID to ChannelNotificationMode.NONE),
            ),
        )

        assertSuppressed(NotificationSuppressionReason.CHANNEL_MODE_NONE, decision)
    }

    @Test
    fun globalMentionsOnlyRequiresAnActualMention() {
        assertSuppressed(
            NotificationSuppressionReason.MENTION_REQUIRED,
            evaluate(preferences = NotificationPreferences(mentionsOnly = true)),
        )
    }

    @Test
    fun ordinaryDirectMessageIsNotAutomaticallyAMention() {
        val direct = channel(serverId = null, type = "DirectMessage")
        val decision = evaluate(
            snapshot = snapshot(server = null, channel = direct, member = null),
            preferences = NotificationPreferences(mentionsOnly = true),
        )

        assertSuppressed(NotificationSuppressionReason.MENTION_REQUIRED, decision)
    }

    @Test
    fun explicitAllIsTheOnlyChannelModeThatBypassesGlobalMentionsOnly() {
        val all = evaluate(
            preferences = NotificationPreferences(
                mentionsOnly = true,
                channelNotificationModes = mapOf(CHANNEL_ID to ChannelNotificationMode.ALL),
            ),
        )
        val mention = evaluate(
            preferences = NotificationPreferences(
                mentionsOnly = false,
                channelNotificationModes = mapOf(CHANNEL_ID to ChannelNotificationMode.MENTION),
            ),
        )

        assertIs<com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision.Notify>(all)
        assertSuppressed(NotificationSuppressionReason.MENTION_REQUIRED, mention)
    }

    @Test
    fun unrestrictedVisibleMessageProducesIntent() {
        val intent = notify(evaluate())

        assertEquals("message", intent.messageId)
        assertEquals(CHANNEL_ID, intent.channelId)
    }

    private companion object {
        const val NOW: Long = NotificationFixtures.NOW
        const val CURRENT_USER_ID: String = NotificationFixtures.CURRENT_USER_ID
        const val AUTHOR_ID: String = NotificationFixtures.AUTHOR_ID
        const val CHANNEL_ID: String = NotificationFixtures.CHANNEL_ID

    }
}

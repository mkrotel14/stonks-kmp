package com.rdxlabs.stonks.feature.notification.domain.service

import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.assertSuppressed
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.channel
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.evaluate
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.message
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.notify
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.snapshot
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationKind
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSuppressionReason
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelNotificationMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class NotificationPolicyMentionTest {
    private val mentionOnly = NotificationPreferences(mentionsOnly = true)

    @Test
    fun currentUserIdMentionIsRecognizedInServerAndDirectMessages() {
        val serverIntent =
            notify(evaluate(message = message(mentionedUserIds = listOf(CURRENT_USER_ID)), preferences = mentionOnly))
        val directIntent = notify(
            evaluate(
                message = message(mentionedUserIds = listOf(CURRENT_USER_ID)),
                snapshot = snapshot(server = null, channel = channel(serverId = null), member = null),
                preferences = mentionOnly,
            ),
        )

        assertEquals(NotificationKind.MENTION, serverIntent.kind)
        assertEquals(NotificationKind.MENTION, directIntent.kind)
    }

    @Test
    fun unrelatedUserIdDoesNotMentionCurrentUser() {
        assertMentionRequired(message(mentionedUserIds = listOf(AUTHOR_ID)))
    }

    @Test
    fun anyCurrentMemberRoleMentionIsRecognized() {
        val intent = notify(
            evaluate(
                message = message(mentionedRoleIds = listOf(OTHER_ROLE_ID, ROLE_ID)),
                preferences = mentionOnly,
            ),
        )

        assertEquals(NotificationKind.MENTION, intent.kind)
    }

    @Test
    fun unrelatedRoleAndMissingMembershipDoNotMentionCurrentUser() {
        assertMentionRequired(message(mentionedRoleIds = listOf(OTHER_ROLE_ID)))
        val noMember = evaluate(
            message = message(mentionedRoleIds = listOf(ROLE_ID)),
            snapshot = snapshot(member = null),
            preferences = mentionOnly,
        )
        assertSuppressed(NotificationSuppressionReason.VIEW_CHANNEL_DENIED, noMember)
    }

    @Test
    fun massMentionFlagBitsAloneDoNotCountAsMentions() {
        assertMentionRequired(message(flags = MessageFlags().withMentionsEveryone(true)))
        assertMentionRequired(message(flags = MessageFlags().withMentionsOnline(true)))
    }

    @Test
    fun everyoneAndOnlineTextMentionsAreServerOnly() {
        assertEquals(
            NotificationKind.MENTION,
            notify(evaluate(message = message(content = "hello @everyone"), preferences = mentionOnly)).kind,
        )
        assertEquals(
            NotificationKind.MENTION,
            notify(evaluate(message = message(content = "hello @online"), preferences = mentionOnly)).kind,
        )

        val direct = evaluate(
            message = message(content = "hello @everyone @online"),
            snapshot = snapshot(server = null, channel = channel(serverId = null), member = null),
            preferences = mentionOnly,
        )
        assertSuppressed(NotificationSuppressionReason.MENTION_REQUIRED, direct)
    }

    @Test
    fun escapedMassMentionTokensAreIgnored() {
        assertMentionRequired(message(content = "\\@everyone and \\@online"))
    }

    @Test
    fun pairedBackslashLeavesTheFollowingMentionActiveLikeDesktopParser() {
        val intent = notify(evaluate(message = message(content = "\\\\@everyone"), preferences = mentionOnly))

        assertEquals(NotificationKind.MENTION, intent.kind)
    }

    @Test
    fun closedInlineAndFencedCodeSpansAreIgnored() {
        assertMentionRequired(message(content = "`@everyone` and ``@online`` and ```@everyone```"))
        assertMentionRequired(message(content = "before ```\n@online\n``` after"))
    }

    @Test
    fun textOutsideClosedCodeStillMentions() {
        val intent = notify(
            evaluate(message = message(content = "`@everyone` then @online"), preferences = mentionOnly),
        )

        assertEquals(NotificationKind.MENTION, intent.kind)
    }

    @Test
    fun unclosedCodeMarkerDoesNotHideFollowingMention() {
        val intent = notify(evaluate(message = message(content = "` @everyone"), preferences = mentionOnly))

        assertEquals(NotificationKind.MENTION, intent.kind)
    }

    @Test
    fun textualMassMentionMatchingIsCaseSensitiveAndSubstringBased() {
        assertMentionRequired(message(content = "@Everyone"))
        val intent = notify(evaluate(message = message(content = "prefix@everyoneSuffix"), preferences = mentionOnly))
        assertEquals(NotificationKind.MENTION, intent.kind)
    }

    @Test
    fun explicitMentionModeAllowsEveryMentionSource() {
        val preferences = NotificationPreferences(
            mentionsOnly = false,
            channelNotificationModes = mapOf(CHANNEL_ID to ChannelNotificationMode.MENTION),
        )

        assertIs<NotificationDecision.Notify>(
            evaluate(message = message(mentionedUserIds = listOf(CURRENT_USER_ID)), preferences = preferences),
        )
    }

    private fun assertMentionRequired(candidate: com.rdxlabs.stonks.feature.messaging.domain.model.Message) {
        assertSuppressed(
            NotificationSuppressionReason.MENTION_REQUIRED,
            evaluate(message = candidate, preferences = mentionOnly),
        )
    }

    private companion object {
        const val CURRENT_USER_ID: String = NotificationFixtures.CURRENT_USER_ID
        const val AUTHOR_ID: String = NotificationFixtures.AUTHOR_ID
        const val ROLE_ID: String = NotificationFixtures.ROLE_ID
        const val OTHER_ROLE_ID: String = NotificationFixtures.OTHER_ROLE_ID
        const val CHANNEL_ID: String = NotificationFixtures.CHANNEL_ID

    }
}

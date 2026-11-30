package com.rdxlabs.stonks.feature.notification.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSystemEvent
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageWebhook
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.attachment
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.channel
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.evaluate
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.message
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.notify
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures.snapshot
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationKind
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSoundCue
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationPolicyIntentTest {
    @Test
    fun serverIntentUsesServerAndChannelTitleWithSenderPrefixedBody() {
        val intent = notify(evaluate())

        assertEquals("Stonks · #general", intent.title)
        assertEquals("Alice: Buy the dip", intent.body)
        assertEquals(NotificationKind.SERVER_MESSAGE, intent.kind)
        assertEquals(NotificationSoundCue.MESSAGE, intent.soundCue)
    }

    @Test
    fun directIntentUsesSenderAsTitleAndContentOnlyAsBody() {
        val direct = channel(serverId = null, type = "DirectMessage")
        val intent = notify(evaluate(snapshot = snapshot(server = null, channel = direct, member = null)))

        assertEquals("Alice", intent.title)
        assertEquals("Buy the dip", intent.body)
        assertEquals(NotificationKind.DIRECT_MESSAGE, intent.kind)
        assertEquals(NotificationSoundCue.MESSAGE, intent.soundCue)
    }

    @Test
    fun senderPrecedenceIsMasqueradeThenWebhookThenUsefulMappedAuthorData() {
        assertEquals(
            "Mask",
            notify(
                evaluate(
                    message = message(
                        masquerade = MessageMasquerade(name = "Mask"),
                        webhook = MessageWebhook("Hook"),
                    ),
                    snapshot = directSnapshot(),
                ),
            ).title,
        )
        assertEquals(
            "Hook",
            notify(
                evaluate(message = message(webhook = MessageWebhook("Hook")), snapshot = directSnapshot()),
            ).title,
        )
        assertEquals("Alice", notify(evaluate(snapshot = directSnapshot())).title)
        assertEquals(
            "alice-user",
            notify(
                evaluate(
                    message = message(authorDisplayName = null, authorUsername = "alice-user"),
                    snapshot = directSnapshot(),
                ),
            ).title,
        )
    }

    @Test
    fun unknownMappedAuthorFallsBackToSnapshotDisplayNameThenUsername() {
        val displayNameFallback = notify(
            evaluate(
                message = message(authorDisplayName = null, authorUsername = "Unknown user"),
                snapshot = directSnapshot(),
            ),
        )
        val usernameFallback = notify(
            evaluate(
                message = message(authorDisplayName = " ", authorUsername = ""),
                snapshot = directSnapshot(
                    users = mapOf(AUTHOR_ID to NotificationFixtures.user(AUTHOR_ID, username = "snapshot-user")),
                ),
            ),
        )

        assertEquals("Sender", displayNameFallback.title)
        assertEquals("snapshot-user", usernameFallback.title)
    }

    @Test
    fun unusableMappedAndSnapshotAuthorDataFallsBackToSomeone() {
        val intent = notify(
            evaluate(
                message = message(authorDisplayName = null, authorUsername = "Unknown user"),
                snapshot = directSnapshot(users = emptyMap()),
            ),
        )

        assertEquals("Someone", intent.title)
    }

    @Test
    fun hiddenContentChangesOnlyBody() {
        val visible = notify(evaluate())
        val hidden = notify(evaluate(preferences = NotificationPreferences(showNotificationContent = false)))

        assertEquals(visible.title, hidden.title)
        assertEquals(visible.kind, hidden.kind)
        assertEquals("New message received", hidden.body)
    }

    @Test
    fun blankContentUsesAttachmentThenGenericActivityFallback() {
        val attachmentIntent = notify(
            evaluate(message = message(content = " \n ", attachments = listOf(attachment()))),
        )
        val activityIntent = notify(
            evaluate(message = message(content = null, system = MessageSystemEvent.UserJoined(AUTHOR_ID))),
        )

        assertEquals("Alice: Sent an attachment", attachmentIntent.body)
        assertEquals("Alice: New activity", activityIntent.body)
    }

    @Test
    fun mentionTokensAreRenderedFromSharedUsersMembersAndRoles() {
        val memberWithNickname = Member(
            id = MemberId(SERVER_ID, CURRENT_USER_ID),
            nickname = "Me",
            pronouns = null,
            avatar = null,
            roleIds = listOf(ROLE_ID),
            timeout = null,
            joinedAt = null,
        )
        val content =
            "hello <@$CURRENT_USER_ID> <%$ROLE_ID> <@01ARZ3NDEKTSV4RRFFQ69G5FAZ> <%01ARZ3NDEKTSV4RRFFQ69G5FAZ>"
        val intent = notify(
            evaluate(
                message = message(content = content),
                snapshot = snapshot(member = memberWithNickname),
            ),
        )

        assertEquals("Alice: hello @Me @Traders @unknown-user @unknown-role", intent.body)
    }

    @Test
    fun mentionCategoryWinsPreferenceSelectionButUsesTheSingleMessageCue() {
        val preferences = NotificationPreferences(
            directMessageSounds = false,
            serverMessageSounds = false,
            mentionSounds = true,
        )
        val serverMention = notify(
            evaluate(message = message(mentionedUserIds = listOf(CURRENT_USER_ID)), preferences = preferences),
        )
        val directMention = notify(
            evaluate(
                message = message(mentionedUserIds = listOf(CURRENT_USER_ID)),
                snapshot = directSnapshot(),
                preferences = preferences,
            ),
        )

        assertEquals(NotificationSoundCue.MESSAGE, serverMention.soundCue)
        assertEquals(NotificationSoundCue.MESSAGE, directMention.soundCue)
    }

    @Test
    fun everyEnabledCategoryProducesTheSingleMessageCue() {
        val server = notify(evaluate())
        val direct = notify(evaluate(snapshot = directSnapshot()))
        val mention = notify(evaluate(message = message(mentionedUserIds = listOf(CURRENT_USER_ID))))

        assertEquals(NotificationSoundCue.MESSAGE, server.soundCue)
        assertEquals(NotificationSoundCue.MESSAGE, direct.soundCue)
        assertEquals(NotificationSoundCue.MESSAGE, mention.soundCue)
        assertEquals(NotificationKind.SERVER_MESSAGE, server.kind)
        assertEquals(NotificationKind.DIRECT_MESSAGE, direct.kind)
        assertEquals(NotificationKind.MENTION, mention.kind)
    }

    @Test
    fun notificationSoundsIsMasterAndEachMessageCategoryCanBeDisabled() {
        val masterOff = notify(
            evaluate(preferences = NotificationPreferences(notificationSounds = false, serverMessageSounds = true)),
        )
        val serverOff = notify(evaluate(preferences = NotificationPreferences(serverMessageSounds = false)))
        val directOff = notify(
            evaluate(
                snapshot = directSnapshot(),
                preferences = NotificationPreferences(directMessageSounds = false),
            ),
        )
        val mentionOff = notify(
            evaluate(
                message = message(mentionedUserIds = listOf(CURRENT_USER_ID)),
                preferences = NotificationPreferences(mentionSounds = false),
            ),
        )

        assertEquals(NotificationSoundCue.NONE, masterOff.soundCue)
        assertEquals(NotificationSoundCue.NONE, serverOff.soundCue)
        assertEquals(NotificationSoundCue.NONE, directOff.soundCue)
        assertEquals(NotificationSoundCue.NONE, mentionOff.soundCue)
    }

    @Test
    fun callSoundsDoesNotControlMessageCandidateSounds() {
        val intent = notify(evaluate(preferences = NotificationPreferences(callSounds = false)))

        assertEquals(NotificationSoundCue.MESSAGE, intent.soundCue)
    }

    @Test
    fun titleAndBodyAreTruncatedAtScalarLimitsWithoutSplittingSurrogatePairs() {
        val longTitle = "a".repeat(119) + "😀" + "discarded"
        val longBody = "b".repeat(499) + "😀" + "discarded"
        val intent = notify(
            evaluate(
                message = message(
                    content = longBody,
                    masquerade = MessageMasquerade(name = longTitle),
                ),
                snapshot = directSnapshot(),
            ),
        )

        assertEquals("a".repeat(119) + "😀", intent.title)
        assertEquals("b".repeat(499) + "😀", intent.body)
        assertFalse(intent.title.last().isHighSurrogate())
        assertFalse(intent.body.last().isHighSurrogate())
    }

    @Test
    fun valuesAtLimitsAreNotChanged() {
        val title = "😀".repeat(120)
        val body = "x".repeat(500)
        val intent = notify(
            evaluate(
                message = message(content = body, masquerade = MessageMasquerade(name = title)),
                snapshot = directSnapshot(),
            ),
        )

        assertEquals(title, intent.title)
        assertEquals(body, intent.body)
        assertTrue(intent.title.length > 120)
    }

    private fun directSnapshot(
        users: Map<String, User> = mapOf(
            AUTHOR_ID to NotificationFixtures.user(AUTHOR_ID, username = "sender", displayName = "Sender"),
        ),
    ) = snapshot(
        server = null,
        channel = channel(serverId = null, type = "DirectMessage"),
        users = users,
        member = null,
    )

    private companion object {
        const val CURRENT_USER_ID: String = NotificationFixtures.CURRENT_USER_ID
        const val AUTHOR_ID: String = NotificationFixtures.AUTHOR_ID
        const val ROLE_ID: String = NotificationFixtures.ROLE_ID
        const val SERVER_ID: String = NotificationFixtures.SERVER_ID

    }
}

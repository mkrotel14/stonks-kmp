package com.rdxlabs.stonks.feature.notification.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class NotificationModelTest {
    @Test
    fun decisionsRetainTypedIntentAndSuppressionData() {
        val intent = NotificationIntent(
            messageId = "message",
            channelId = "channel",
            title = "Title",
            body = "Body",
            kind = NotificationKind.MENTION,
            soundCue = NotificationSoundCue.MESSAGE,
        )

        assertEquals(intent, (NotificationDecision.Notify(intent) as NotificationDecision.Notify).intent)
        assertEquals(
            NotificationSuppressionReason.CHANNEL_MUTED,
            (NotificationDecision.Suppress(NotificationSuppressionReason.CHANNEL_MUTED) as NotificationDecision.Suppress).reason,
        )
    }
}

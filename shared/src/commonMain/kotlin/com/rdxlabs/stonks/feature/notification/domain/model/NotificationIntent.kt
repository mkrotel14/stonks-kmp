package com.rdxlabs.stonks.feature.notification.domain.model

public data class NotificationIntent(
    val messageId: String,
    val channelId: String,
    val title: String,
    val body: String,
    val kind: NotificationKind,
    val soundCue: NotificationSoundCue,
)

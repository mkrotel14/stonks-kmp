package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class NotificationPreferences(
    val desktopNotifications: Boolean = true,
    val notificationSounds: Boolean = true,
    val directMessageSounds: Boolean = true,
    val serverMessageSounds: Boolean = true,
    val mentionSounds: Boolean = true,
    val callSounds: Boolean = true,
    val mentionsOnly: Boolean = false,
    val channelNotificationModes: Map<String, ChannelNotificationMode> = emptyMap(),
    val channelMutes: Map<String, ChannelMute> = emptyMap(),
    val showNotificationContent: Boolean = true,
)

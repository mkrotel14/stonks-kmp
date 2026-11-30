package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class NotificationPreferencesPatch(
    val desktopNotifications: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val notificationSounds: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val directMessageSounds: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val serverMessageSounds: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val mentionSounds: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val callSounds: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val mentionsOnly: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val channelNotificationModes: PreferenceUpdate<Map<String, ChannelNotificationMode>> = PreferenceUpdate.Keep,
    val channelMutes: PreferenceUpdate<Map<String, ChannelMute>> = PreferenceUpdate.Keep,
    val showNotificationContent: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: NotificationPreferences): NotificationPreferences = value.copy(
        desktopNotifications = desktopNotifications.resolve(value.desktopNotifications),
        notificationSounds = notificationSounds.resolve(value.notificationSounds),
        directMessageSounds = directMessageSounds.resolve(value.directMessageSounds),
        serverMessageSounds = serverMessageSounds.resolve(value.serverMessageSounds),
        mentionSounds = mentionSounds.resolve(value.mentionSounds),
        callSounds = callSounds.resolve(value.callSounds),
        mentionsOnly = mentionsOnly.resolve(value.mentionsOnly),
        channelNotificationModes = channelNotificationModes.resolve(value.channelNotificationModes),
        channelMutes = channelMutes.resolve(value.channelMutes),
        showNotificationContent = showNotificationContent.resolve(value.showNotificationContent),
    )
}

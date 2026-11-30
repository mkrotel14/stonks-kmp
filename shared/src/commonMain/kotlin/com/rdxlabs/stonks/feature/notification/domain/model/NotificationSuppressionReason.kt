package com.rdxlabs.stonks.feature.notification.domain.model

public enum class NotificationSuppressionReason {
    DUPLICATE,
    DESKTOP_NOTIFICATIONS_DISABLED,
    SELF_AUTHORED,
    CHANNEL_NOT_FOUND,
    VIEW_CHANNEL_DENIED,
    MESSAGE_SUPPRESSES_NOTIFICATIONS,
    CALL_STARTED,
    CHANNEL_MUTED,
    CHANNEL_MODE_NONE,
    MENTION_REQUIRED,
}

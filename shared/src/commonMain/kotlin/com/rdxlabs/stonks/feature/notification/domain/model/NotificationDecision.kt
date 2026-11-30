package com.rdxlabs.stonks.feature.notification.domain.model

public sealed interface NotificationDecision {
    public data class Notify(val intent: NotificationIntent) : NotificationDecision

    public data class Suppress(val reason: NotificationSuppressionReason) : NotificationDecision
}

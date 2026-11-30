package com.rdxlabs.stonks.feature.notification.coordination

public fun interface NotificationClock {
    public fun nowEpochMilliseconds(): Long
}

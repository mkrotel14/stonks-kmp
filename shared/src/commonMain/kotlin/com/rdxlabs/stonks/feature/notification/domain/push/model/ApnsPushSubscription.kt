package com.rdxlabs.stonks.feature.notification.domain.push.model

public data class ApnsPushSubscription(
    val deviceToken: String,
) : PushSubscription {
    override fun toString(): String = "ApnsPushSubscription(deviceToken=<redacted>)"
}

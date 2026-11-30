package com.rdxlabs.stonks.feature.notification.domain.push.model

public data class WebPushSubscription(
    val endpoint: String,
    val p256dh: String,
    val auth: String,
) : PushSubscription {
    override fun toString(): String =
        "WebPushSubscription(endpoint=<redacted>, p256dh=<redacted>, auth=<redacted>)"
}

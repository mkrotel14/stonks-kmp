package com.rdxlabs.stonks.feature.notification.data.push.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class PushSubscriptionDto(
    val endpoint: String,
    val p256dh: String,
    val auth: String,
) {
    override fun toString(): String =
        "PushSubscriptionDto(endpoint=<redacted>, p256dh=<redacted>, auth=<redacted>)"
}

package com.rdxlabs.stonks.feature.notification.domain.push.model

public data class FcmPushSubscription(
    val registrationToken: String,
) : PushSubscription {
    override fun toString(): String = "FcmPushSubscription(registrationToken=<redacted>)"
}

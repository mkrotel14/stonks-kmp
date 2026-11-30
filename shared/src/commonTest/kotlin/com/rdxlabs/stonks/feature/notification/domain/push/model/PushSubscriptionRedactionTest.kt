package com.rdxlabs.stonks.feature.notification.domain.push.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PushSubscriptionRedactionTest {
    @Test
    fun everySubscriptionRedactsSecretsFromToString() {
        val subscriptions = listOf(
            ApnsPushSubscription("apns-device-secret"),
            FcmPushSubscription("fcm-registration-secret"),
            WebPushSubscription(
                "https://push.example/subscription-secret",
                "p256dh-secret",
                "auth-secret",
            ),
        )
        val secrets = listOf(
            "apns-device-secret",
            "fcm-registration-secret",
            "subscription-secret",
            "p256dh-secret",
            "auth-secret",
        )

        subscriptions.forEach { subscription ->
            assertTrue(subscription.toString().contains("<redacted>"))
            secrets.forEach { secret -> assertFalse(subscription.toString().contains(secret)) }
        }
    }
}

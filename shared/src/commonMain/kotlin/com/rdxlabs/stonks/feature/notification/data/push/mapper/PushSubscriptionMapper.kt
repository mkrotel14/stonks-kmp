package com.rdxlabs.stonks.feature.notification.data.push.mapper

import com.rdxlabs.stonks.feature.notification.data.push.dto.PushSubscriptionDto
import com.rdxlabs.stonks.feature.notification.domain.push.model.ApnsPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.FcmPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.PushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.WebPushSubscription

internal object PushSubscriptionMapper {
    fun toDto(subscription: PushSubscription): PushSubscriptionDto = when (subscription) {
        is ApnsPushSubscription -> PushSubscriptionDto(
            endpoint = "apn",
            p256dh = "",
            auth = subscription.deviceToken,
        )

        is FcmPushSubscription -> PushSubscriptionDto(
            endpoint = "fcm",
            p256dh = "",
            auth = subscription.registrationToken,
        )

        is WebPushSubscription -> PushSubscriptionDto(
            endpoint = subscription.endpoint,
            p256dh = subscription.p256dh,
            auth = subscription.auth,
        )
    }
}

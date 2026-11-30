package com.rdxlabs.stonks.feature.notification.data.push.mapper

import com.rdxlabs.stonks.feature.notification.data.push.dto.PushSubscriptionDto
import com.rdxlabs.stonks.feature.notification.domain.push.model.ApnsPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.FcmPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.WebPushSubscription
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PushSubscriptionMapperTest {
    @Test
    fun mapsApnsToSentinelEndpointWithStructurallyEmptyKey() {
        assertEquals(
            PushSubscriptionDto("apn", "", "device-token"),
            PushSubscriptionMapper.toDto(ApnsPushSubscription("device-token")),
        )
    }

    @Test
    fun mapsFcmToSentinelEndpointWithStructurallyEmptyKey() {
        assertEquals(
            PushSubscriptionDto("fcm", "", "registration-token"),
            PushSubscriptionMapper.toDto(FcmPushSubscription("registration-token")),
        )
    }

    @Test
    fun mapsEveryWebPushFieldWithoutModification() {
        val dto = PushSubscriptionMapper.toDto(
            WebPushSubscription("https://push.example/sub", "public-key", "auth-secret"),
        )
        assertEquals(PushSubscriptionDto("https://push.example/sub", "public-key", "auth-secret"), dto)
        assertFalse(dto.toString().contains("push.example"))
        assertFalse(dto.toString().contains("public-key"))
        assertFalse(dto.toString().contains("auth-secret"))
    }
}

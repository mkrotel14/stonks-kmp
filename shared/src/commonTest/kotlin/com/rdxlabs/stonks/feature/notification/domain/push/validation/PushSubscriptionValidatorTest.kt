package com.rdxlabs.stonks.feature.notification.domain.push.validation

import com.rdxlabs.stonks.feature.notification.domain.push.model.ApnsPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.FcmPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.WebPushSubscription
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PushSubscriptionValidatorTest {
    @Test
    fun acceptsValidApnsFcmAndHttpsWebSubscriptionsAtBounds() {
        assertTrue(PushSubscriptionValidator.validate(ApnsPushSubscription("a")).isEmpty())
        assertTrue(
            PushSubscriptionValidator.validate(
                FcmPushSubscription("f".repeat(PushSubscriptionValidator.MAX_TOKEN_LENGTH)),
            ).isEmpty(),
        )
        val endpointPrefix = "https://push.example/"
        assertTrue(
            PushSubscriptionValidator.validate(
                WebPushSubscription(
                    endpointPrefix + "e".repeat(PushSubscriptionValidator.MAX_ENDPOINT_LENGTH - endpointPrefix.length),
                    "p".repeat(PushSubscriptionValidator.MAX_KEY_LENGTH),
                    "a".repeat(PushSubscriptionValidator.MAX_KEY_LENGTH),
                ),
            ).isEmpty(),
        )
    }

    @Test
    fun rejectsBlankAndOversizedNativeTokens() {
        assertEquals(
            listOf("deviceToken"),
            PushSubscriptionValidator.validate(ApnsPushSubscription(" ")).map { it.field },
        )
        assertEquals(
            listOf("registrationToken"),
            PushSubscriptionValidator.validate(
                FcmPushSubscription("x".repeat(PushSubscriptionValidator.MAX_TOKEN_LENGTH + 1)),
            ).map { it.field },
        )
    }

    @Test
    fun rejectsUnsafeOrOversizedWebEndpointsAndInvalidKeys() {
        listOf(
            "http://push.example/sub",
            "https://",
            "https://user:password@push.example/sub",
            "https://push.example/sub#fragment",
            "https://push.example/raw space",
            "https://push.example/\u0000",
            "x".repeat(PushSubscriptionValidator.MAX_ENDPOINT_LENGTH + 1),
        ).forEach { endpoint ->
            assertTrue(
                PushSubscriptionValidator.validate(WebPushSubscription(endpoint, "key", "auth"))
                    .any { it.field == "endpoint" },
                endpoint,
            )
        }

        val issues = PushSubscriptionValidator.validate(
            WebPushSubscription(
                endpoint = "https://push.example/sub",
                p256dh = " ",
                auth = "a".repeat(PushSubscriptionValidator.MAX_KEY_LENGTH + 1),
            ),
        )
        assertEquals(listOf("p256dh", "auth"), issues.map { it.field })
    }
}

package com.rdxlabs.stonks.feature.notification.domain.push.validation

import com.rdxlabs.stonks.feature.notification.domain.push.model.ApnsPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.FcmPushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.PushSubscription
import com.rdxlabs.stonks.feature.notification.domain.push.model.WebPushSubscription
import io.ktor.http.URLProtocol
import io.ktor.http.Url

public object PushSubscriptionValidator {
    public const val MAX_TOKEN_LENGTH: Int = 4_096
    public const val MAX_ENDPOINT_LENGTH: Int = 4_096
    public const val MAX_KEY_LENGTH: Int = 4_096

    public fun validate(subscription: PushSubscription): List<PushSubscriptionValidationIssue> = when (subscription) {
        is ApnsPushSubscription -> validateSecret(subscription.deviceToken, "deviceToken", MAX_TOKEN_LENGTH)
        is FcmPushSubscription -> validateSecret(subscription.registrationToken, "registrationToken", MAX_TOKEN_LENGTH)
        is WebPushSubscription -> buildList {
            if (!isValidWebEndpoint(subscription.endpoint)) {
                add(
                    issue(
                        "endpoint",
                        "must be an absolute HTTPS URL containing at most $MAX_ENDPOINT_LENGTH characters"
                    )
                )
            }
            addAll(validateSecret(subscription.p256dh, "p256dh", MAX_KEY_LENGTH))
            addAll(validateSecret(subscription.auth, "auth", MAX_KEY_LENGTH))
        }
    }

    private fun validateSecret(
        value: String,
        field: String,
        maximumLength: Int,
    ): List<PushSubscriptionValidationIssue> =
        if (value.isNotBlank() && value.length <= maximumLength) emptyList()
        else listOf(issue(field, "must be non-blank and contain at most $maximumLength characters"))

    private fun isValidWebEndpoint(value: String): Boolean {
        if (value.isBlank() || value.length > MAX_ENDPOINT_LENGTH ||
            value.any { it.isWhitespace() || it.isISOControl() }
        ) return false
        val authority = value.removePrefix("https://").substringBefore('/').substringBefore('?').substringBefore('#')
        if (!value.startsWith("https://") || authority.isBlank()) return false
        return runCatching {
            val url = Url(value)
            url.protocol == URLProtocol.HTTPS &&
                    url.host.isNotBlank() &&
                    url.user == null &&
                    url.password == null &&
                    url.fragment.isEmpty()
        }.getOrDefault(false)
    }

    private fun issue(field: String, message: String): PushSubscriptionValidationIssue =
        PushSubscriptionValidationIssue(field, message)
}

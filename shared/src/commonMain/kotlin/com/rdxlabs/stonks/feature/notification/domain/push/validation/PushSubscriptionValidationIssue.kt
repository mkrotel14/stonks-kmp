package com.rdxlabs.stonks.feature.notification.domain.push.validation

public data class PushSubscriptionValidationIssue(
    val field: String,
    val message: String,
)

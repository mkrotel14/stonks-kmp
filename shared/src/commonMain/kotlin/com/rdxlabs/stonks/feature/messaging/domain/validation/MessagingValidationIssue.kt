package com.rdxlabs.stonks.feature.messaging.domain.validation

public data class MessagingValidationIssue(
    val field: String,
    val message: String,
)

package com.rdxlabs.stonks.feature.messaging.domain.model

public data class ReplyIntent(
    val messageId: String,
    val mentionAuthor: Boolean = false,
    val failIfNotExists: Boolean = true,
)

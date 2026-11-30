package com.rdxlabs.stonks.feature.messaging.domain.model

public data class TimelineRollback(
    val token: OptimisticMutationToken,
    val messageId: String,
    val previousMessage: Message?,
    val previousIndex: Int,
)

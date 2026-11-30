package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageSearchRequest(
    val query: String? = null,
    val pinnedOnly: Boolean = false,
    val beforeMessageId: String? = null,
    val afterMessageId: String? = null,
    val sort: MessageSort = MessageSort.RELEVANCE,
    val limit: Int = MessageQuery.DEFAULT_LIMIT,
)

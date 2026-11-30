package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface MessageQuery {
    public val limit: Int

    public data class History(
        val beforeMessageId: String? = null,
        val afterMessageId: String? = null,
        val sort: MessageSort = MessageSort.LATEST,
        override val limit: Int = DEFAULT_LIMIT,
    ) : MessageQuery

    public data class Nearby(
        val messageId: String,
        override val limit: Int = DEFAULT_LIMIT,
    ) : MessageQuery

    public companion object {
        public const val DEFAULT_LIMIT: Int = 50
    }
}

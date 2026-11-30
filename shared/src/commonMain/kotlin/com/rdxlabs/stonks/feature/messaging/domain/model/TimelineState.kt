package com.rdxlabs.stonks.feature.messaging.domain.model

public data class TimelineState(
    val channelId: String? = null,
    val generation: Long = 0,
    val phase: TimelinePhase = TimelinePhase.Idle,
    val messages: List<Message> = emptyList(),
    val hasMore: Boolean = false,
    val hasGap: Boolean = false,
    val maximumMessageCount: Int = DEFAULT_MAXIMUM_MESSAGE_COUNT,
    val fetchMutationReplay: List<MessagingGatewayMutation> = emptyList(),
    val rollbacks: Map<String, TimelineRollback> = emptyMap(),
) {
    init {
        require(maximumMessageCount >= 1)
    }

    public val owner: TimelineOwner? get() = channelId?.let { TimelineOwner(it, generation) }

    public companion object {
        public const val DEFAULT_MAXIMUM_MESSAGE_COUNT: Int = 500
    }
}

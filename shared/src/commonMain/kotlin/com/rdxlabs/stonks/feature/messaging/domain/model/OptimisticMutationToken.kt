package com.rdxlabs.stonks.feature.messaging.domain.model

public data class OptimisticMutationToken(
    val value: String,
    val owner: TimelineOwner,
    val kind: Kind,
) {
    public enum class Kind {
        SEND,
        EDIT,
        DELETE,
        PIN,
        REACTION,
    }
}

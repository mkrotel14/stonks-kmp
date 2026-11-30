package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface ReactionRemoval {
    public data object CurrentUser : ReactionRemoval
    public data class User(val userId: String) : ReactionRemoval
    public data object AllUsers : ReactionRemoval
}

package com.rdxlabs.stonks.feature.gateway.domain.model

public data class UserPatch(
    val username: String? = null,
    val displayName: String? = null,
    val status: UserStatus? = null,
    val online: Boolean? = null,
    val relationship: String? = null,
    val clearedFields: Set<String> = emptySet(),
    val autoAway: Boolean? = null,
)

package com.rdxlabs.stonks.feature.settings.privacy.domain.model

public data class BlockedUser(
    val id: String,
    val username: String,
    val displayName: String?,
)

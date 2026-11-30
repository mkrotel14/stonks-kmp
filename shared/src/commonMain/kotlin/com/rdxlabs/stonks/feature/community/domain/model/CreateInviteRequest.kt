package com.rdxlabs.stonks.feature.community.domain.model

public data class CreateInviteRequest(
    val maximumUses: Long? = null,
    val expiresAt: String? = null,
)

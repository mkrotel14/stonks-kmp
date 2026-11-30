package com.rdxlabs.stonks.feature.community.domain.model

public data class BanMemberRequest(
    val reason: String? = null,
    val deleteMessageSeconds: Long? = null,
)

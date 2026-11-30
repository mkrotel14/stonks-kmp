package com.rdxlabs.stonks.feature.gateway.domain.model

public data class MemberPatch(
    val nickname: String? = null,
    val pronouns: String? = null,
    val roleIds: List<String>? = null,
    val timeout: String? = null,
    val clearedFields: Set<String> = emptySet(),
)

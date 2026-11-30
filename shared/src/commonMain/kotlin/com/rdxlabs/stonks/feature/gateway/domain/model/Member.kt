package com.rdxlabs.stonks.feature.gateway.domain.model

public data class Member(
    val id: MemberId,
    val nickname: String?,
    val pronouns: String?,
    val avatar: FileReference?,
    val roleIds: List<String>,
    val timeout: String?,
    val joinedAt: String?,
)

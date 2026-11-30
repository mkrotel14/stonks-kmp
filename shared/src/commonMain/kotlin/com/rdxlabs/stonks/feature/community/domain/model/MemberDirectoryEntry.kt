package com.rdxlabs.stonks.feature.community.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.User

public data class MemberDirectoryEntry(
    val member: Member,
    val user: User,
)

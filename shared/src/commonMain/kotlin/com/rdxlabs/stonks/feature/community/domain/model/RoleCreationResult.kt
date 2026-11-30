package com.rdxlabs.stonks.feature.community.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.Role

public data class RoleCreationResult(
    val roleId: String,
    val role: Role,
)

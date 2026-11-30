package com.rdxlabs.stonks.feature.community.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride

public data class SetRolePermissionsRequest(
    val roleId: String,
    val permissions: PermissionOverride,
)

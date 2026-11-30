package com.rdxlabs.stonks.feature.gateway.domain.model

public data class Role(
    val id: String,
    val name: String,
    val rank: Long?,
    val colour: String?,
    val hoist: Boolean,
    val icon: FileReference?,
    val permissions: PermissionOverride,
)

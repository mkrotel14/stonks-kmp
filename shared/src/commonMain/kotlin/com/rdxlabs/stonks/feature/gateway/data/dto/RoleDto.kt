package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class RoleDto(
    val name: String,
    val rank: Long? = null,
    val colour: String? = null,
    val hoist: Boolean = false,
    val icon: FileReferenceDto? = null,
    val permissions: PermissionOverrideDto = PermissionOverrideDto(),
)

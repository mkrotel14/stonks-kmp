@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class CreatedRoleDto(
    @SerialName("_id") @JsonNames("id", "role_id", "roleId") val id: String? = null,
    val role: CreatedRoleValueDto? = null,
    val name: String? = null,
    val rank: Long? = null,
    @JsonNames("color") val colour: String? = null,
    val hoist: Boolean = false,
    val icon: FileReferenceDto? = null,
    val permissions: PermissionOverrideDto = PermissionOverrideDto(),
) {
    fun resolvedId(): String = id ?: role?.id
    ?: error("Created role response did not contain a role ID")

    fun resolvedRole(): RoleDto = role?.toRole() ?: RoleDto(
        name = requireNotNull(name) { "Created role response did not contain role details" },
        rank = rank,
        colour = colour,
        hoist = hoist,
        icon = icon,
        permissions = permissions,
    )
}

@Serializable
internal data class CreatedRoleValueDto(
    @SerialName("_id") @JsonNames("id", "role_id", "roleId") val id: String? = null,
    val name: String,
    val rank: Long? = null,
    @JsonNames("color") val colour: String? = null,
    val hoist: Boolean = false,
    val icon: FileReferenceDto? = null,
    val permissions: PermissionOverrideDto = PermissionOverrideDto(),
) {
    fun toRole(): RoleDto = RoleDto(name, rank, colour, hoist, icon, permissions)
}

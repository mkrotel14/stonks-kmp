@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class RoleDto(
    val name: String,
    val rank: Long? = null,
    @JsonNames("color") val colour: String? = null,
    val hoist: Boolean = false,
    val icon: FileReferenceDto? = null,
    val permissions: PermissionOverrideDto = PermissionOverrideDto(),
)

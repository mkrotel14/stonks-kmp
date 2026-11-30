@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class PermissionOverrideDto(
    @JsonNames("allow") val a: Long = 0,
    @JsonNames("deny") val d: Long = 0,
)

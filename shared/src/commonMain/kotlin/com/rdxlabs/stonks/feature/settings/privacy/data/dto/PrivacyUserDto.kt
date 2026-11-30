package com.rdxlabs.stonks.feature.settings.privacy.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PrivacyUserDto(
    @SerialName("_id") val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
    val relations: List<RelationshipDto> = emptyList(),
)

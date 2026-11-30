package com.rdxlabs.stonks.feature.settings.privacy.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class RelationshipDto(
    @SerialName("_id") val userId: String,
    val status: String,
)

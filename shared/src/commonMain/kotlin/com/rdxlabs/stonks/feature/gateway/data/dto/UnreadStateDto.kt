package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class UnreadStateDto(
    @SerialName("_id") val id: UnreadIdDto,
    @SerialName("last_id") val lastId: String? = null,
    val mentions: List<String> = emptyList(),
)

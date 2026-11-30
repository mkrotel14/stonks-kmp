package com.rdxlabs.stonks.feature.settings.session.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SessionInfoDto(
    @SerialName("_id") val id: String,
    val name: String,
)

package com.rdxlabs.stonks.feature.settings.session.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class EditSessionRequestDto(
    @SerialName("friendly_name") val friendlyName: String,
)

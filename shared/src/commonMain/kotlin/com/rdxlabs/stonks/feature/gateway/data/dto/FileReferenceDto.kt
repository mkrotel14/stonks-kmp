package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class FileReferenceDto(
    @SerialName("_id") val id: String,
    val tag: String,
    @SerialName("content_type") val contentType: String? = null,
)

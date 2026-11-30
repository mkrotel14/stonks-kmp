@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.settings.profile.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class ProfileAssetDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val tag: String,
    @SerialName("content_type") @JsonNames("contentType") val contentType: String? = null,
)

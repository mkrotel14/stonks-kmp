@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.settings.profile.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class ProfileUserDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val username: String,
    @SerialName("display_name") @JsonNames("displayName") val displayName: String? = null,
    val pronouns: String? = null,
    val avatar: ProfileAssetDto? = null,
    val status: ProfileStatusDto? = null,
)

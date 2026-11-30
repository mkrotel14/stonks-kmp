@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class UserDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val username: String,
    val discriminator: String? = null,
    @SerialName("display_name") @JsonNames("displayName") val displayName: String? = null,
    val pronouns: String? = null,
    val avatar: FileReferenceDto? = null,
    val status: UserStatusDto? = null,
    val online: Boolean = false,
    val privileged: Boolean = false,
    val relationship: String? = null,
    val bot: JsonElement? = null,
)

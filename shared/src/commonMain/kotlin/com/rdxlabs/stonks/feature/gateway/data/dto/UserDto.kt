package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class UserDto(
    @SerialName("_id") val id: String,
    val username: String,
    val discriminator: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    val pronouns: String? = null,
    val avatar: FileReferenceDto? = null,
    val status: UserStatusDto? = null,
    val online: Boolean = false,
    val privileged: Boolean = false,
    val relationship: String? = null,
    val bot: JsonElement? = null,
    @SerialName("auto_away") val autoAway: Boolean = false,
)

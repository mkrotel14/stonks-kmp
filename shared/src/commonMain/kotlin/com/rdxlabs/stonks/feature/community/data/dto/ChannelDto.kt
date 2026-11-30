@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class ChannelDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    @SerialName("channel_type") @JsonNames("channelType") val type: String,
    val name: String? = null,
    val description: String? = null,
    val server: String? = null,
    val recipients: List<String> = emptyList(),
    @SerialName("last_message_id") @JsonNames("lastMessageId") val lastMessageId: String? = null,
    val owner: String? = null,
    val permissions: Long? = null,
    @SerialName("default_permissions") @JsonNames("defaultPermissions")
    val defaultPermissions: PermissionOverrideDto? = null,
    @SerialName("role_permissions") @JsonNames("rolePermissions")
    val rolePermissions: Map<String, PermissionOverrideDto> = emptyMap(),
    val slowmode: Long? = null,
    val nsfw: Boolean = false,
    val voice: VoiceInfoDto? = null,
)

/** See the gateway feature's `VoiceInfoDto`: presence marks a voice-enabled channel. */
@Serializable
internal data class VoiceInfoDto(
    @SerialName("max_users") val maxUsers: Int? = null,
)

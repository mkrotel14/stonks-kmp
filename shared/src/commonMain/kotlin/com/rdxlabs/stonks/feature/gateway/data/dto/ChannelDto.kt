package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ChannelDto(
    @SerialName("_id") val id: String,
    @SerialName("channel_type") val type: String,
    val name: String? = null,
    val description: String? = null,
    val server: String? = null,
    val recipients: List<String> = emptyList(),
    @SerialName("last_message_id") val lastMessageId: String? = null,
    val owner: String? = null,
    val permissions: Long? = null,
    @SerialName("default_permissions") val defaultPermissions: PermissionOverrideDto? = null,
    @SerialName("role_permissions") val rolePermissions: Map<String, PermissionOverrideDto> = emptyMap(),
    val slowmode: Long? = null,
    val nsfw: Boolean = false,
    val voice: VoiceInfoDto? = null,
)

/**
 * Voice configuration attached to a channel. Channels of type `TextChannel`
 * can be voice-enabled through this object — `channel_type` alone is not a
 * reliable voice signal on this backend.
 */
@Serializable
internal data class VoiceInfoDto(
    @SerialName("max_users") val maxUsers: Int? = null,
)

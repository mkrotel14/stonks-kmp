package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class UpdateMemberRequestDto(
    val nickname: String? = null,
    val pronouns: String? = null,
    val avatar: String? = null,
    val roles: List<String>? = null,
    val timeout: String? = null,
    @SerialName("can_publish") val canPublish: Boolean? = null,
    @SerialName("can_receive") val canReceive: Boolean? = null,
    @SerialName("voice_channel") val voiceChannel: String? = null,
    val remove: List<String> = emptyList(),
)

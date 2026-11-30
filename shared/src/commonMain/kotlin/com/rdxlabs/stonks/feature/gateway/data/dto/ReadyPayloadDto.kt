package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ReadyPayloadDto(
    val users: List<UserDto>,
    val servers: List<ServerDto>,
    val channels: List<ChannelDto>,
    val members: List<MemberDto>,
    @SerialName("channel_unreads") val unreads: List<UnreadStateDto>,
    @SerialName("voice_states") val voiceStates: List<VoiceStateDto>,
)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class JoinedInviteDto(
    val server: ServerDto,
    val channels: List<ChannelDto> = emptyList(),
)

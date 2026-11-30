package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class InviteListDto(
    val invites: List<InviteDto> = emptyList(),
)

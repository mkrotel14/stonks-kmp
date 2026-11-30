package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class VoiceStateDto(val id: String, val participants: List<VoiceParticipantDto> = emptyList())

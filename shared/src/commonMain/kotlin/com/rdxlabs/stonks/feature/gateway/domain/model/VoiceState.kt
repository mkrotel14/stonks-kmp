package com.rdxlabs.stonks.feature.gateway.domain.model

public data class VoiceState(
    val channelId: String,
    val participants: Map<String, VoiceParticipant>,
)

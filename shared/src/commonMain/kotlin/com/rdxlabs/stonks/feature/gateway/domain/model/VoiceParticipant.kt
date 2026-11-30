package com.rdxlabs.stonks.feature.gateway.domain.model

public data class VoiceParticipant(
    val userId: String,
    val joinedAt: String,
    val receiving: Boolean,
    val publishing: Boolean,
    val screensharing: Boolean,
    val camera: Boolean,
)

/** Partial update to a voice participant; null fields are left unchanged. */
public data class VoiceParticipantPatch(
    val userId: String,
    val joinedAt: String? = null,
    val receiving: Boolean? = null,
    val publishing: Boolean? = null,
    val screensharing: Boolean? = null,
    val camera: Boolean? = null,
)

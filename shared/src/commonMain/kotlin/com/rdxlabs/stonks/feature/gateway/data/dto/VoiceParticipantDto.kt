package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
internal data class VoiceParticipantDto(
    val id: String,
    @SerialName("joined_at") val joinedAt: JsonPrimitive? = null,
    @SerialName("is_receiving") val receiving: Boolean = false,
    @SerialName("is_publishing") val publishing: Boolean = false,
    val screensharing: Boolean = false,
    val camera: Boolean = false,
)

/**
 * Partial voice state as sent by `UserVoiceStateUpdate`: only the changed
 * fields are present, so everything except the user id is optional.
 */
@Serializable
internal data class VoiceParticipantPatchDto(
    val id: String,
    @SerialName("joined_at") val joinedAt: JsonPrimitive? = null,
    @SerialName("is_receiving") val receiving: Boolean? = null,
    @SerialName("is_publishing") val publishing: Boolean? = null,
    val screensharing: Boolean? = null,
    val camera: Boolean? = null,
)

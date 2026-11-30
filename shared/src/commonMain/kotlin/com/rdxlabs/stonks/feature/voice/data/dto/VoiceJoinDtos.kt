package com.rdxlabs.stonks.feature.voice.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class JoinVoiceCallRequestDto(
    val node: String? = null,
    @SerialName("force_disconnect") val forceDisconnect: Boolean,
)

@Serializable
internal data class VoiceJoinResponseDto(
    val token: String,
    val url: String? = null,
)

@Serializable
internal data class VoiceConfigRootDto(
    val features: VoiceConfigFeaturesDto? = null,
)

@Serializable
internal data class VoiceConfigFeaturesDto(
    val livekit: VoiceConfigLiveKitDto? = null,
)

@Serializable
internal data class VoiceConfigLiveKitDto(
    val enabled: Boolean = false,
    val nodes: List<VoiceNodeDto> = emptyList(),
)

@Serializable
internal data class VoiceNodeDto(
    val name: String,
    @SerialName("public_url") val publicUrl: String? = null,
)

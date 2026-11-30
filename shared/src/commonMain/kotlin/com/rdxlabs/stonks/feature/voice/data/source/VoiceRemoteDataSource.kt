package com.rdxlabs.stonks.feature.voice.data.source

import com.rdxlabs.stonks.feature.voice.data.dto.VoiceJoinResponseDto
import com.rdxlabs.stonks.feature.voice.data.dto.VoiceNodeDto

internal interface VoiceRemoteDataSource {
    suspend fun listVoiceNodes(apiUrl: String): List<VoiceNodeDto>

    suspend fun joinVoiceCall(
        apiUrl: String,
        token: String,
        channelId: String,
        node: String?,
    ): VoiceJoinResponseDto
}

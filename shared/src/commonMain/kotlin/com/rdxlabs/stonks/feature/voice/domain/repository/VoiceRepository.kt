package com.rdxlabs.stonks.feature.voice.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.voice.domain.model.VoiceJoinCredentials

public interface VoiceRepository {
    /**
     * Asks the backend for LiveKit credentials for [channelId]. Any previous
     * voice connection owned by the session is disconnected server-side.
     */
    public suspend fun joinChannel(
        deployment: Deployment,
        channelId: String,
    ): OperationResult<VoiceJoinCredentials>
}

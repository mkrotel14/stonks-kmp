package com.rdxlabs.stonks.feature.voice.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.voice.data.source.KtorVoiceRemoteDataSource
import com.rdxlabs.stonks.feature.voice.domain.repository.VoiceRepository

public object VoiceRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): VoiceRepository = DefaultVoiceRepository(
        remoteDataSource = KtorVoiceRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

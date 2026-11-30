package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.network.HttpClientFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.messaging.data.source.KtorMessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.repository.AttachmentRepository

public object AttachmentRepositoryFactory {
    public fun create(sessionStore: SecureSessionStore): AttachmentRepository = DefaultAttachmentRepository(
        remoteDataSource = KtorMessagingRemoteDataSource(HttpClientFactory.create()),
        sessionStore = sessionStore,
    )
}

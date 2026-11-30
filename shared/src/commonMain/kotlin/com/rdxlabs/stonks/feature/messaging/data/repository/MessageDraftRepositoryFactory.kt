package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.messaging.data.persistence.MessageDraftLocalDataSource
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessageDraftRepository
import kotlinx.serialization.json.Json

public object MessageDraftRepositoryFactory {
    public fun create(store: KeyValueStore): MessageDraftRepository {
        val json = Json {
            encodeDefaults = true
            explicitNulls = false
            ignoreUnknownKeys = true
        }
        return DefaultMessageDraftRepository(MessageDraftLocalDataSource(store, json))
    }
}

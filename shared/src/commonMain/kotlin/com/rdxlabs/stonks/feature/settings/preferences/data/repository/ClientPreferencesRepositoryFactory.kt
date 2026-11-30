package com.rdxlabs.stonks.feature.settings.preferences.data.repository

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.settings.preferences.data.persistence.ClientPreferencesCodec
import com.rdxlabs.stonks.feature.settings.preferences.data.persistence.ClientPreferencesLocalDataSource
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository
import kotlinx.serialization.json.Json

public object ClientPreferencesRepositoryFactory {
    public fun create(store: KeyValueStore): ClientPreferencesRepository {
        val json = Json {
            encodeDefaults = true
            explicitNulls = false
            ignoreUnknownKeys = true
        }
        return DefaultClientPreferencesRepository(
            ClientPreferencesLocalDataSource(store, ClientPreferencesCodec(json)),
        )
    }
}

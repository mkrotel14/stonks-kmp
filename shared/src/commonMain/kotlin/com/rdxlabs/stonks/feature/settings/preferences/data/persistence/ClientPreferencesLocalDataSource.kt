package com.rdxlabs.stonks.feature.settings.preferences.data.persistence

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences


internal class ClientPreferencesLocalDataSource(
    private val store: KeyValueStore,
    private val codec: ClientPreferencesCodec,
) {
    suspend fun load(): ClientPreferences {
        val encoded = store.read(ClientPreferencesStorage.KEY) ?: return ClientPreferences.defaults()
        val decoded = codec.decode(encoded)
        if (decoded.migrated) store.write(ClientPreferencesStorage.KEY, codec.encode(decoded.preferences))
        return decoded.preferences
    }

    suspend fun save(preferences: ClientPreferences) {
        store.write(ClientPreferencesStorage.KEY, codec.encode(preferences))
    }

    suspend fun clear() {
        store.remove(ClientPreferencesStorage.KEY)
    }
}

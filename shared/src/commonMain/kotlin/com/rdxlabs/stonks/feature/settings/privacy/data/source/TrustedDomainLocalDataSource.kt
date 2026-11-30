package com.rdxlabs.stonks.feature.settings.privacy.data.source

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.settings.privacy.data.dto.StoredTrustedDomainsDto
import com.rdxlabs.stonks.feature.settings.privacy.data.mapper.TrustedDomainMapper
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal class TrustedDomainLocalDataSource(
    private val store: KeyValueStore,
    private val json: Json,
) {
    suspend fun load(): List<String> {
        val encoded = store.read(STORAGE_KEY) ?: return emptyList()
        val stored = try {
            json.decodeFromString<StoredTrustedDomainsDto>(encoded)
        } catch (_: SerializationException) {
            return emptyList()
        } catch (_: IllegalArgumentException) {
            return emptyList()
        }
        return TrustedDomainMapper.normalizeAll(stored.hosts) ?: emptyList()
    }

    suspend fun save(hosts: List<String>) {
        store.write(
            STORAGE_KEY,
            json.encodeToString(StoredTrustedDomainsDto.serializer(), StoredTrustedDomainsDto(hosts))
        )
    }

    suspend fun clear() {
        store.remove(STORAGE_KEY)
    }

    internal companion object {
        const val STORAGE_KEY: String = "settings.privacy.trusted_domains.v1"
    }
}

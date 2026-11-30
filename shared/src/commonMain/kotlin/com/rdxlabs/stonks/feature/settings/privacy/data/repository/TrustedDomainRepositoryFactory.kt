package com.rdxlabs.stonks.feature.settings.privacy.data.repository

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.settings.privacy.data.source.TrustedDomainLocalDataSource
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.TrustedDomainRepository
import kotlinx.serialization.json.Json

public object TrustedDomainRepositoryFactory {
    public fun create(store: KeyValueStore): TrustedDomainRepository {
        val json = Json { encodeDefaults = true; explicitNulls = false; ignoreUnknownKeys = true }
        return DefaultTrustedDomainRepository(TrustedDomainLocalDataSource(store, json))
    }
}

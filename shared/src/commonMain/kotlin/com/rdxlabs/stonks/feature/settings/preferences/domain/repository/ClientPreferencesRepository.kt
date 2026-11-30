package com.rdxlabs.stonks.feature.settings.preferences.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch

public interface ClientPreferencesRepository {
    public suspend fun get(): OperationResult<ClientPreferences>

    public suspend fun replace(preferences: ClientPreferences): OperationResult<ClientPreferences>

    public suspend fun update(patch: ClientPreferencesPatch): OperationResult<ClientPreferences>

    public suspend fun reset(): OperationResult<ClientPreferences>
}

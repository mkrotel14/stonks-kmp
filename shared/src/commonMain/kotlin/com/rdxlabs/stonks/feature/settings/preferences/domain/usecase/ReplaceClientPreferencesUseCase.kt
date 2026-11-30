package com.rdxlabs.stonks.feature.settings.preferences.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository

public class ReplaceClientPreferencesUseCase(
    private val repository: ClientPreferencesRepository,
) {
    public suspend operator fun invoke(preferences: ClientPreferences): OperationResult<ClientPreferences> =
        repository.replace(preferences)
}

package com.rdxlabs.stonks.feature.settings.preferences.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository

public class UpdateClientPreferencesUseCase(
    private val repository: ClientPreferencesRepository,
) {
    public suspend operator fun invoke(patch: ClientPreferencesPatch): OperationResult<ClientPreferences> =
        repository.update(patch)
}

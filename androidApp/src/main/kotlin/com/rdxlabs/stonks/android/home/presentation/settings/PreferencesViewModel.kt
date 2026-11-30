package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Shared updater for client-preference settings pages, applied live. */
class PreferencesViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val preferences: StateFlow<ClientPreferences> = container.clientPreferences

    fun update(patch: ClientPreferencesPatch) {
        viewModelScope.launch {
            val result = container.clientPreferencesRepository.update(patch)
            if (result is OperationResult.Success) {
                container.refreshClientPreferences(result.value)
            }
        }
    }
}

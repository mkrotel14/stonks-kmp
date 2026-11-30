package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AccentColor
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AppearancePreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PreferenceUpdate
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.Theme
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Appearance settings: client preferences applied live across the app. */
class AppearanceViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val preferences: StateFlow<com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences> =
        container.clientPreferences

    fun setTheme(theme: Theme) {
        update(AppearancePreferencesPatch(theme = PreferenceUpdate.Set(theme)))
    }

    fun setAccent(hex: String) {
        update(AppearancePreferencesPatch(accent = PreferenceUpdate.Set(AccentColor(hex))))
    }

    fun setCompactMode(enabled: Boolean) {
        update(AppearancePreferencesPatch(compactMode = PreferenceUpdate.Set(enabled)))
    }

    fun setReducedMotion(enabled: Boolean) {
        update(AppearancePreferencesPatch(reducedMotion = PreferenceUpdate.Set(enabled)))
    }

    private fun update(patch: AppearancePreferencesPatch) {
        viewModelScope.launch {
            val result = container.clientPreferencesRepository.update(
                ClientPreferencesPatch(appearance = patch),
            )
            if (result is OperationResult.Success) {
                container.refreshClientPreferences(result.value)
            }
        }
    }
}

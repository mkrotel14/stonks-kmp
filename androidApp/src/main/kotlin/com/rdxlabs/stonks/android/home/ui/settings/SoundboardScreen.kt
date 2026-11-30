package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.PreferencesViewModel
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PreferenceUpdate
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.SoundboardPreferencesPatch

/** Soundboard settings: playback volume, synced with desktop. */
@Composable
fun SoundboardScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: PreferencesViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PreferencesViewModel(container) }
        },
    )
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val soundboard = preferences.soundboard

    SettingsScaffold(title = "Soundboard", onBack = onBack) {
        SettingsSectionLabel("Playback")
        SettingsCard {
            SettingsSlider(
                label = "Soundboard volume",
                value = soundboard.volume,
                onValueChange = {
                    viewModel.update(
                        ClientPreferencesPatch(
                            soundboard = SoundboardPreferencesPatch(volume = PreferenceUpdate.Set(it)),
                        ),
                    )
                },
            )
        }
        Text(
            text = "Sound clips are stored on the desktop client and are not synced to mobile yet. " +
                "The volume preference syncs across clients.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

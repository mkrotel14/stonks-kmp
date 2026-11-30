package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Schedule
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
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.DateFormat
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.LocalizationPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PreferenceUpdate
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.TimeFormat

private data class LanguageOption(val code: String, val label: String)

/** Languages the desktop client ships; kept in sync across clients. */
private val Languages = listOf(
    LanguageOption("en", "English"),
    LanguageOption("pt-BR", "Português (Brasil)"),
)

/** Language and date/time formatting, synced with desktop. */
@Composable
fun LanguageScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: PreferencesViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PreferencesViewModel(container) }
        },
    )
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val localization = preferences.localization

    fun set(patch: LocalizationPreferencesPatch) =
        viewModel.update(ClientPreferencesPatch(localization = patch))

    SettingsScaffold(title = "Language", onBack = onBack) {
        SettingsSectionLabel("Language")
        SettingsCard {
            Languages.forEach { language ->
                SettingsEntry(
                    label = language.label,
                    icon = Icons.Default.Flag,
                    onClick = { set(LocalizationPreferencesPatch(language = PreferenceUpdate.Set(language.code))) },
                    selected = localization.language == language.code,
                )
            }
        }
        Text(
            text = "The mobile interface ships in English for now; this preference " +
                "syncs with the desktop client.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )

        SettingsSectionLabel("Time format")
        SettingsCard {
            SettingsEntry(
                label = "24-hour",
                icon = Icons.Default.Schedule,
                onClick = { set(LocalizationPreferencesPatch(timeFormat = PreferenceUpdate.Set(TimeFormat.TWENTY_FOUR_HOUR))) },
                selected = localization.timeFormat == TimeFormat.TWENTY_FOUR_HOUR,
            )
            SettingsEntry(
                label = "12-hour",
                icon = Icons.Default.Schedule,
                onClick = { set(LocalizationPreferencesPatch(timeFormat = PreferenceUpdate.Set(TimeFormat.TWELVE_HOUR))) },
                selected = localization.timeFormat == TimeFormat.TWELVE_HOUR,
            )
        }

        SettingsSectionLabel("Date format")
        SettingsCard {
            SettingsEntry(
                label = "Day first (25/10/2026)",
                icon = Icons.Default.CalendarMonth,
                onClick = { set(LocalizationPreferencesPatch(dateFormat = PreferenceUpdate.Set(DateFormat.DAY_FIRST))) },
                selected = localization.dateFormat == DateFormat.DAY_FIRST,
            )
            SettingsEntry(
                label = "Month first (10/25/2026)",
                icon = Icons.Default.CalendarMonth,
                onClick = { set(LocalizationPreferencesPatch(dateFormat = PreferenceUpdate.Set(DateFormat.MONTH_FIRST))) },
                selected = localization.dateFormat == DateFormat.MONTH_FIRST,
            )
            SettingsEntry(
                label = "Year first (2026/10/25)",
                icon = Icons.Default.CalendarMonth,
                onClick = { set(LocalizationPreferencesPatch(dateFormat = PreferenceUpdate.Set(DateFormat.YEAR_FIRST))) },
                selected = localization.dateFormat == DateFormat.YEAR_FIRST,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

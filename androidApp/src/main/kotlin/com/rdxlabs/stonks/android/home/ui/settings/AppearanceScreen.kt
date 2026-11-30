package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DensitySmall
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.AppearanceViewModel
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.Theme

private data class AccentPreset(val name: String, val hex: String)

/** Matches the desktop presets plus the Stonks brand violet. */
private val AccentPresets = listOf(
    AccentPreset("Desktop", "#777cc1"),
    AccentPreset("Stonks", "#7C5CFC"),
    AccentPreset("Blurple", "#5865F2"),
    AccentPreset("Mint", "#3BA55D"),
    AccentPreset("Amber", "#FAA61A"),
    AccentPreset("Crimson", "#ED4245"),
    AccentPreset("Magenta", "#EB459E"),
    AccentPreset("Cyan", "#00B8D4"),
)

/** Appearance settings page: theme, accent color, density, applied live. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: AppearanceViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AppearanceViewModel(container) }
        },
    )
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val appearance = preferences.appearance

    SettingsScaffold(title = "Appearance", onBack = onBack) {
        SettingsSectionLabel("Theme")
        SettingsCard {
            SettingsEntry(
                label = "System",
                icon = Icons.Default.BrightnessAuto,
                onClick = { viewModel.setTheme(Theme.SYSTEM) },
                selected = appearance.theme == Theme.SYSTEM,
            )
            SettingsEntry(
                label = "Dark",
                icon = Icons.Default.DarkMode,
                onClick = { viewModel.setTheme(Theme.DARK) },
                selected = appearance.theme == Theme.DARK,
            )
            SettingsEntry(
                label = "Light",
                icon = Icons.Default.LightMode,
                onClick = { viewModel.setTheme(Theme.LIGHT) },
                selected = appearance.theme == Theme.LIGHT,
            )
        }

        SettingsSectionLabel("Accent color")
        SettingsCard {
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AccentPresets.forEach { preset ->
                    val color = runCatching {
                        Color(android.graphics.Color.parseColor(preset.hex))
                    }.getOrDefault(MaterialTheme.colorScheme.primary)
                    val selected = appearance.accent.value.equals(preset.hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (selected) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { viewModel.setAccent(preset.hex) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = preset.name,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = "Applied across the app, like the desktop client.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            )
        }

        SettingsSectionLabel("Chat")
        SettingsCard {
            SettingsToggle(
                label = "Compact mode",
                subtitle = "Denser messages without repeated avatars",
                icon = Icons.Default.DensitySmall,
                checked = appearance.compactMode,
                onCheckedChange = viewModel::setCompactMode,
            )
            SettingsToggle(
                label = "Reduced motion",
                subtitle = "Minimize animations and transitions",
                icon = Icons.Default.SlowMotionVideo,
                checked = appearance.reducedMotion,
                onCheckedChange = viewModel::setReducedMotion,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

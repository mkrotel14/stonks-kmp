package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.PreferencesViewModel
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaQuality
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NoiseSuppressionMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PreferenceUpdate

private fun MediaQuality.label(): String = when (this) {
    MediaQuality.P720_30 -> "720p · 30 FPS"
    MediaQuality.P1080_30 -> "1080p · 30 FPS"
    MediaQuality.P1080_60 -> "1080p · 60 FPS"
}

/**
 * Voice & video settings, mirroring the desktop page: bordered section cards,
 * accordion pickers, and toggles with descriptions. Device pickers are
 * omitted — Android routes audio through the system.
 */
@Composable
fun VoiceVideoScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: PreferencesViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PreferencesViewModel(container) }
        },
    )
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val media = preferences.media

    var expandedAccordion by remember { mutableStateOf<String?>(null) }

    fun set(patch: MediaPreferencesPatch) =
        viewModel.update(ClientPreferencesPatch(media = patch))

    SettingsScaffold(title = "Voice & Video", onBack = onBack) {
        SettingsSectionLabel("Volume")
        SettingsCard {
            SettingsSlider(
                label = "Microphone",
                description = "Level that other call participants hear",
                value = media.microphoneVolume,
                onValueChange = { set(MediaPreferencesPatch(microphoneVolume = PreferenceUpdate.Set(it))) },
            )
            SettingsSlider(
                label = "Output volume",
                description = "Volume of received audio",
                value = media.outputVolume,
                onValueChange = { set(MediaPreferencesPatch(outputVolume = PreferenceUpdate.Set(it))) },
            )
        }

        SettingsSectionLabel("Voice processing")
        SettingsCard {
            SettingsAccordion(
                label = "Noise suppression",
                icon = Icons.Default.Grain,
                valueLabel = when (media.noiseSuppressionMode) {
                    NoiseSuppressionMode.RNNOISE -> "RNNoise"
                    NoiseSuppressionMode.DISABLED -> "Off"
                },
                expanded = expandedAccordion == "noise",
                onToggle = {
                    expandedAccordion = if (expandedAccordion == "noise") null else "noise"
                },
                options = listOf(
                    SettingsAccordionOption(
                        title = "RNNoise",
                        subtitle = "Neural noise suppression",
                        selected = media.noiseSuppressionMode == NoiseSuppressionMode.RNNOISE,
                        onSelect = {
                            set(MediaPreferencesPatch(noiseSuppressionMode = PreferenceUpdate.Set(NoiseSuppressionMode.RNNOISE)))
                            expandedAccordion = null
                        },
                    ),
                    SettingsAccordionOption(
                        title = "Off",
                        subtitle = null,
                        selected = media.noiseSuppressionMode == NoiseSuppressionMode.DISABLED,
                        onSelect = {
                            set(MediaPreferencesPatch(noiseSuppressionMode = PreferenceUpdate.Set(NoiseSuppressionMode.DISABLED)))
                            expandedAccordion = null
                        },
                    ),
                ),
            )
            SettingsToggle(
                label = "Echo cancellation",
                subtitle = "Reduce audio feedback from speakers",
                icon = Icons.Default.Hearing,
                checked = media.echoCancellation,
                onCheckedChange = { set(MediaPreferencesPatch(echoCancellation = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Automatic gain control",
                subtitle = "Keep microphone volume consistent",
                icon = Icons.Default.Tune,
                checked = media.automaticGainControl,
                onCheckedChange = { set(MediaPreferencesPatch(automaticGainControl = PreferenceUpdate.Set(it))) },
            )
        }

        SettingsSectionLabel("Video")
        SettingsCard {
            SettingsAccordion(
                label = "Camera quality",
                icon = Icons.Default.Videocam,
                valueLabel = media.cameraQuality.label(),
                expanded = expandedAccordion == "camera",
                onToggle = {
                    expandedAccordion = if (expandedAccordion == "camera") null else "camera"
                },
                options = MediaQuality.entries.map { quality ->
                    SettingsAccordionOption(
                        title = quality.label(),
                        subtitle = null,
                        selected = media.cameraQuality == quality,
                        onSelect = {
                            set(MediaPreferencesPatch(cameraQuality = PreferenceUpdate.Set(quality)))
                            expandedAccordion = null
                        },
                    )
                },
            )
            SettingsToggle(
                label = "Ask for camera quality",
                subtitle = "Confirm the quality when turning the camera on",
                icon = Icons.Default.Videocam,
                checked = media.alwaysAskCameraQuality,
                onCheckedChange = { set(MediaPreferencesPatch(alwaysAskCameraQuality = PreferenceUpdate.Set(it))) },
            )
        }

        SettingsSectionLabel("Screen sharing")
        SettingsCard {
            SettingsAccordion(
                label = "Screen-share quality",
                icon = Icons.Default.ScreenShare,
                valueLabel = media.screenShareQuality.label(),
                expanded = expandedAccordion == "screenshare",
                onToggle = {
                    expandedAccordion = if (expandedAccordion == "screenshare") null else "screenshare"
                },
                options = MediaQuality.entries.map { quality ->
                    SettingsAccordionOption(
                        title = quality.label(),
                        subtitle = null,
                        selected = media.screenShareQuality == quality,
                        onSelect = {
                            set(MediaPreferencesPatch(screenShareQuality = PreferenceUpdate.Set(quality)))
                            expandedAccordion = null
                        },
                    )
                },
            )
            SettingsToggle(
                label = "Share system audio",
                subtitle = "Include device audio when sharing the screen",
                icon = Icons.Default.ScreenShare,
                checked = media.screenShareAudio,
                onCheckedChange = { set(MediaPreferencesPatch(screenShareAudio = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Ask for screen-share quality",
                subtitle = "Confirm the quality every time you share",
                icon = Icons.Default.ScreenShare,
                checked = media.alwaysAskScreenShareQuality,
                onCheckedChange = { set(MediaPreferencesPatch(alwaysAskScreenShareQuality = PreferenceUpdate.Set(it))) },
            )
        }

        Text(
            text = "These preferences sync with the desktop client and apply to calls. " +
                "Audio routing itself is handled by Android.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Visibility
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
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PreferenceUpdate

/** Notification settings: delivery and sound preferences, synced with desktop. */
@Composable
fun NotificationsScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: PreferencesViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PreferencesViewModel(container) }
        },
    )
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val notifications = preferences.notifications

    fun set(patch: NotificationPreferencesPatch) =
        viewModel.update(ClientPreferencesPatch(notifications = patch))

    SettingsScaffold(title = "Notifications", onBack = onBack) {
        SettingsSectionLabel("Delivery")
        SettingsCard {
            SettingsToggle(
                label = "Show notifications",
                subtitle = "Requires the system notification permission",
                icon = Icons.Default.Notifications,
                checked = notifications.desktopNotifications,
                onCheckedChange = { set(NotificationPreferencesPatch(desktopNotifications = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Mentions only",
                subtitle = "Only notify when you are mentioned",
                icon = Icons.Default.AlternateEmail,
                checked = notifications.mentionsOnly,
                onCheckedChange = { set(NotificationPreferencesPatch(mentionsOnly = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Show message content",
                subtitle = "Include the message text in notifications",
                icon = Icons.Default.Visibility,
                checked = notifications.showNotificationContent,
                onCheckedChange = { set(NotificationPreferencesPatch(showNotificationContent = PreferenceUpdate.Set(it))) },
            )
        }

        SettingsSectionLabel("Sounds")
        SettingsCard {
            SettingsToggle(
                label = "Notification sounds",
                icon = Icons.Default.NotificationsActive,
                checked = notifications.notificationSounds,
                onCheckedChange = { set(NotificationPreferencesPatch(notificationSounds = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Direct messages",
                icon = Icons.Default.ChatBubble,
                checked = notifications.directMessageSounds,
                onCheckedChange = { set(NotificationPreferencesPatch(directMessageSounds = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Server messages",
                icon = Icons.Default.Tag,
                checked = notifications.serverMessageSounds,
                onCheckedChange = { set(NotificationPreferencesPatch(serverMessageSounds = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Mentions",
                icon = Icons.Default.AlternateEmail,
                checked = notifications.mentionSounds,
                onCheckedChange = { set(NotificationPreferencesPatch(mentionSounds = PreferenceUpdate.Set(it))) },
            )
            SettingsToggle(
                label = "Calls",
                icon = Icons.Default.Call,
                checked = notifications.callSounds,
                onCheckedChange = { set(NotificationPreferencesPatch(callSounds = PreferenceUpdate.Set(it))) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

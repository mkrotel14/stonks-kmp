package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.PrivacyViewModel
import com.rdxlabs.stonks.android.home.ui.AvatarMonogram
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

/** Privacy settings page: blocked users with unblock. */
@Composable
fun PrivacyScreen(
    deployment: Deployment,
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: PrivacyViewModel = viewModel(
        key = "privacy-${deployment.url}",
        factory = viewModelFactory {
            initializer { PrivacyViewModel(deployment, container.privacySettingsRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScaffold(title = "Privacy", onBack = onBack) {
        state.errorMessage?.let { SettingsBanner(it, isError = true) }

        SettingsSectionLabel("Blocked users")
        when {
            state.loading -> Text(
                text = "Loading…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )

            state.blockedUsers.isEmpty() -> Text(
                text = "You haven't blocked anyone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )

            else -> state.blockedUsers.forEach { user ->
                SheetListItem(
                    title = user.displayName ?: user.username,
                    subtitle = "@${user.username}",
                    onClick = { },
                    leading = { AvatarMonogram(user.displayName ?: user.username, size = 36.dp) },
                    trailing = {
                        TextButton(onClick = { viewModel.unblock(user.id) }) {
                            Text("Unblock", color = MaterialTheme.colorScheme.primary)
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

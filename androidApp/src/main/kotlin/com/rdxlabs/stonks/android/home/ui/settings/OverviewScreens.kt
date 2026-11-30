package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.android.home.model.UiServer
import com.rdxlabs.stonks.android.home.presentation.settings.ChannelOverviewViewModel
import com.rdxlabs.stonks.android.home.presentation.settings.ServerOverviewViewModel
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

/** Server overview: name and description, editable like the desktop page. */
@Composable
fun ServerOverviewScreen(
    deployment: Deployment,
    container: AppContainer,
    server: UiServer,
    onBack: () -> Unit,
) {
    val viewModel: ServerOverviewViewModel = viewModel(
        key = "server-overview-${server.id}",
        factory = viewModelFactory {
            initializer {
                ServerOverviewViewModel(
                    deployment = deployment,
                    communityRepository = container.communityRepository,
                    serverId = server.id,
                    initialName = server.name,
                    initialDescription = server.description.orEmpty(),
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScaffold(title = "Server overview", onBack = onBack) {
        state.errorMessage?.let { SettingsBanner(it, isError = true) }
        state.successMessage?.let { SettingsBanner(it, isError = false) }

        SettingsSectionLabel("Server")
        OverviewForm(
            nameLabel = "Server name",
            descriptionLabel = "Description",
            initialName = state.name,
            initialDescription = state.description,
            saving = state.saving,
            onSave = viewModel::save,
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** Channel overview: name, topic, and the NSFW marker. */
@Composable
fun ChannelOverviewScreen(
    deployment: Deployment,
    container: AppContainer,
    channel: UiChannel,
    onBack: () -> Unit,
) {
    val viewModel: ChannelOverviewViewModel = viewModel(
        key = "channel-overview-${channel.id}",
        factory = viewModelFactory {
            initializer {
                ChannelOverviewViewModel(
                    deployment = deployment,
                    communityRepository = container.communityRepository,
                    channelId = channel.id,
                    initialName = channel.name,
                    initialDescription = channel.description.orEmpty(),
                    initialNsfw = channel.nsfw,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScaffold(title = "Channel overview", onBack = onBack) {
        state.errorMessage?.let { SettingsBanner(it, isError = true) }
        state.successMessage?.let { SettingsBanner(it, isError = false) }

        SettingsSectionLabel("Channel")
        OverviewForm(
            nameLabel = "Channel name",
            descriptionLabel = "Topic",
            initialName = state.name,
            initialDescription = state.description,
            saving = state.saving,
            onSave = viewModel::save,
        )

        SettingsSectionLabel("Content")
        SettingsCard {
            SettingsToggle(
                label = "Age-restricted channel",
                subtitle = "Mark this channel as NSFW",
                icon = Icons.Default.Tag,
                checked = state.nsfw,
                onCheckedChange = viewModel::setNsfw,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun OverviewForm(
    nameLabel: String,
    descriptionLabel: String,
    initialName: String,
    initialDescription: String,
    saving: Boolean,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    val dirty = name != initialName || description != initialDescription

    SettingsCard {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(nameLabel) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(descriptionLabel) },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Button(
            onClick = { onSave(name, description) },
            enabled = dirty && name.isNotBlank() && !saving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(if (saving) "Saving…" else "Save changes")
        }
    }
}

package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.SessionsViewModel
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession

/** Sessions settings page: devices signed into the account. */
@Composable
fun SessionsScreen(
    deployment: Deployment,
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: SessionsViewModel = viewModel(
        key = "sessions-${deployment.url}",
        factory = viewModelFactory {
            initializer {
                SessionsViewModel(
                    deployment,
                    container.sessionSettingsRepository,
                    container.accountSecurityRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    var renameTarget by remember { mutableStateOf<AccountSession?>(null) }
    var revokeTarget by remember { mutableStateOf<AccountSession?>(null) }
    var confirmRevokeAll by remember { mutableStateOf(false) }

    SettingsScaffold(title = "Sessions", onBack = onBack) {
        state.errorMessage?.let { SettingsBanner(it, isError = true) }

        SettingsSectionLabel("Active sessions")
        when {
            state.loading -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }

            state.sessions.isEmpty() -> Text(
                text = "No sessions found.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )

            else -> state.sessions.forEach { session ->
                SheetListItem(
                    title = session.name,
                    subtitle = if (session.isCurrent) "This device" else null,
                    onClick = { renameTarget = session },
                    leading = {
                        androidx.compose.material3.Icon(
                            Icons.Default.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailing = {
                        if (!session.isCurrent) {
                            TextButton(onClick = { revokeTarget = session }) {
                                Text("Revoke", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        if (state.sessions.any { !it.isCurrent }) {
            SettingsEntry(
                label = "Log out all other sessions",
                icon = Icons.Default.Devices,
                onClick = { confirmRevokeAll = true },
                danger = true,
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    renameTarget?.let { session ->
        var name by remember { mutableStateOf(session.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename session", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Session name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.rename(session.id, name.trim())
                        renameTarget = null
                    },
                    enabled = name.isNotBlank(),
                ) {
                    Text("Save", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }

    revokeTarget?.let { session ->
        PasswordConfirmDialog(
            title = "Revoke “${session.name}”?",
            body = "This signs the session out immediately. Confirm with your password.",
            busy = state.busy,
            onDismiss = {
                viewModel.dismissError()
                revokeTarget = null
            },
            onConfirm = { password ->
                viewModel.revoke(session.id, password)
                revokeTarget = null
            },
        )
    }

    if (confirmRevokeAll) {
        PasswordConfirmDialog(
            title = "Log out all other sessions?",
            body = "Every other device will be signed out. Confirm with your password.",
            busy = state.busy,
            onDismiss = {
                viewModel.dismissError()
                confirmRevokeAll = false
            },
            onConfirm = { password ->
                viewModel.revokeAllOthers(password)
                confirmRevokeAll = false
            },
        )
    }
}

@Composable
private fun PasswordConfirmDialog(
    title: String,
    body: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = password.isNotBlank() && !busy,
            ) {
                Text("Confirm", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

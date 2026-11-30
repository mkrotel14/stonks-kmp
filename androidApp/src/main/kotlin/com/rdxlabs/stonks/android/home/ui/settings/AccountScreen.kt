package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.AccountViewModel
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

/** Account settings page: credential changes backed by the account API. */
@Composable
fun AccountScreen(
    deployment: Deployment,
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: AccountViewModel = viewModel(
        key = "account-${deployment.url}",
        factory = viewModelFactory {
            initializer { AccountViewModel(deployment, container.accountSecurityRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    var dialog by remember { mutableStateOf<AccountDialog?>(null) }

    SettingsScaffold(title = "Account", onBack = onBack) {
        state.errorMessage?.let { SettingsBanner(it, isError = true) }
        state.successMessage?.let { SettingsBanner(it, isError = false) }

        SettingsSectionLabel("Account")
        SettingsInfoRow(label = "Email", value = state.email ?: "…")

        SettingsSectionLabel("Security")
        val mfa = state.mfa
        SettingsInfoRow(
            label = "Two-factor authentication",
            value = when {
                mfa == null -> "…"
                mfa.totpMfa -> "TOTP enabled"
                mfa.emailMfa -> "Email OTP enabled"
                else -> "Disabled"
            },
        )

        SettingsSectionLabel("Change credentials")
        SettingsEntry(
            label = "Change username",
            icon = Icons.Default.Badge,
            onClick = { dialog = AccountDialog.USERNAME },
        )
        SettingsEntry(
            label = "Change email",
            icon = Icons.Default.AlternateEmail,
            onClick = { dialog = AccountDialog.EMAIL },
        )
        SettingsEntry(
            label = "Change password",
            icon = Icons.Default.Lock,
            onClick = { dialog = AccountDialog.PASSWORD },
        )
        Spacer(Modifier.height(24.dp))
    }

    when (dialog) {
        AccountDialog.USERNAME -> CredentialDialog(
            title = "Change username",
            primaryLabel = "New username",
            onDismiss = {
                viewModel.dismissMessages()
                dialog = null
            },
            onConfirm = { value, password -> viewModel.changeUsername(value, password) },
        )

        AccountDialog.EMAIL -> CredentialDialog(
            title = "Change email",
            primaryLabel = "New email",
            keyboardType = KeyboardType.Email,
            onDismiss = {
                viewModel.dismissMessages()
                dialog = null
            },
            onConfirm = { value, password -> viewModel.changeEmail(value, password) },
        )

        AccountDialog.PASSWORD -> CredentialDialog(
            title = "Change password",
            primaryLabel = "New password",
            primaryIsPassword = true,
            onDismiss = {
                viewModel.dismissMessages()
                dialog = null
            },
            onConfirm = { value, password -> viewModel.changePassword(value, password) },
        )

        null -> Unit
    }
}

private enum class AccountDialog { USERNAME, EMAIL, PASSWORD }

@Composable
private fun CredentialDialog(
    title: String,
    primaryLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (value: String, currentPassword: String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    primaryIsPassword: Boolean = false,
) {
    var value by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            androidx.compose.foundation.layout.Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(primaryLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    visualTransformation = if (primaryIsPassword) {
                        PasswordVisualTransformation()
                    } else {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Current password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value.trim(), password) },
                enabled = value.isNotBlank() && password.isNotBlank(),
            ) {
                Text("Confirm", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun SettingsInfoRow(label: String, value: String) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun SettingsBanner(message: String, isError: Boolean) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.primary
        },
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
}

package com.rdxlabs.stonks.android.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.auth.model.AuthenticationAction
import com.rdxlabs.stonks.android.auth.model.AuthenticationRoute
import com.rdxlabs.stonks.android.auth.model.AuthenticationUiState
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod

@Composable
fun MfaScreen(
    state: AuthenticationUiState,
    onAction: (AuthenticationAction) -> Unit,
) {
    val methods = state.mfaChallenge?.allowedMethods.orEmpty()
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Two-factor authentication",
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "This account needs an extra verification step.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                methods.forEachIndexed { index, method ->
                    SegmentedButton(
                        selected = state.mfaMethod == method,
                        onClick = { onAction(AuthenticationAction.MfaMethodChanged(method)) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = methods.size),
                    ) {
                        Text(
                            when (method) {
                                MfaMethod.TOTP -> "Authenticator"
                                MfaMethod.PASSWORD -> "Password"
                                MfaMethod.RECOVERY_CODE -> "Recovery"
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = state.mfaCode,
                onValueChange = { onAction(AuthenticationAction.MfaCodeChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        when (state.mfaMethod) {
                            MfaMethod.PASSWORD -> "Password"
                            MfaMethod.RECOVERY_CODE -> "Recovery code"
                            else -> "Authentication code"
                        },
                    )
                },
                singleLine = true,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (state.mfaMethod == MfaMethod.TOTP) {
                        KeyboardType.Number
                    } else {
                        KeyboardType.Text
                    },
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onAction(AuthenticationAction.CompleteMfa) },
                ),
            )

            state.errorMessage?.let { error ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { onAction(AuthenticationAction.CompleteMfa) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && state.mfaCode.isNotBlank(),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Verify")
                }
            }
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.TextButton(
                onClick = { onAction(AuthenticationAction.Navigate(AuthenticationRoute.LOGIN)) },
                enabled = !state.isLoading,
            ) {
                Text("Back to sign in")
            }
        }
    }
}

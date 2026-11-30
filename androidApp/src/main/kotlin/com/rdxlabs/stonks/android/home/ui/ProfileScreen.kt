package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.design.StonksColors
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.presentation.settings.ProfileEditViewModel
import com.rdxlabs.stonks.android.home.ui.settings.SettingsBanner
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

/**
 * Profile settings page: identity fields backed by the profile API,
 * mirroring the desktop Profile settings page.
 */
@Composable
fun ProfileScreen(
    deployment: Deployment,
    container: AppContainer,
    userId: String,
    onBack: () -> Unit,
) {
    val viewModel: ProfileEditViewModel = viewModel(
        key = "profile-$userId",
        factory = viewModelFactory {
            initializer { ProfileEditViewModel(deployment, userId, container.profileRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    var displayName by remember { mutableStateOf<String?>(null) }
    var pronouns by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var about by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.snapshot) {
        val snapshot = state.snapshot ?: return@LaunchedEffect
        if (displayName == null) displayName = snapshot.displayName.orEmpty()
        if (pronouns == null) pronouns = snapshot.pronouns.orEmpty()
        if (status == null) status = snapshot.statusText.orEmpty()
        if (about == null) about = snapshot.profileContent.orEmpty()
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            state.errorMessage?.let { SettingsBanner(it, isError = true) }
            if (state.saved) {
                SettingsBanner("Profile saved.", isError = false)
            }

            if (state.loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                return@Column
            }

            Text(
                text = "Edit global profile",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))

            ProfileField("Display name", displayName.orEmpty()) { displayName = it }
            ProfileField("Pronouns", pronouns.orEmpty()) { pronouns = it }
            ProfileField("Status", status.orEmpty(), placeholder = "What are you up to?") {
                status = it
            }
            ProfileField(
                "About me",
                about.orEmpty(),
                placeholder = "Tell people a little about yourself.",
                singleLine = false,
            ) {
                about = it
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    viewModel.save(
                        displayName.orEmpty(),
                        pronouns.orEmpty(),
                        status.orEmpty(),
                        about.orEmpty(),
                    )
                },
                enabled = !state.saving,
                modifier = Modifier
                    .align(Alignment.End)
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = if (state.saving) "Saving…" else "Save profile",
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    placeholder: String? = null,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = placeholder?.let { { Text(it) } },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            shape = RoundedCornerShape(12.dp),
        )
    }
}

package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.model.HomeUiMapper
import com.rdxlabs.stonks.android.home.model.UiServer
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.CommunityInvite
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import kotlinx.coroutines.launch

/** Server invite management: list, create, copy, and revoke invite codes. */
@Composable
fun InvitesScreen(
    deployment: Deployment,
    container: AppContainer,
    server: UiServer,
    onBack: () -> Unit,
) {
    val snapshot by container.gatewayRepository.snapshot.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var invites by remember { mutableStateOf<List<CommunityInvite>>(emptyList()) }
    var revokingFor by remember { mutableStateOf<CommunityInvite?>(null) }
    var createdCode by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            loading = true
            val result = container.communityRepository.listInvites(deployment, server.id)
            if (result is OperationResult.Success) {
                invites = result.value
            }
            loading = false
        }
    }

    LaunchedEffect(server.id) { refresh() }

    SettingsScaffold(title = "Invites", onBack = onBack) {
        SettingsHeader(title = server.name, subtitle = "Invite codes")

        SettingsSectionLabel("Create")
        SettingsCard {
            SettingsEntry(
                label = if (creating) "Creating…" else "Create invite",
                icon = Icons.Default.Add,
                enabled = !creating,
                onClick = {
                    val live = snapshot ?: return@SettingsEntry
                    val channel = HomeUiMapper.firstTextChannel(live, server.id) ?: return@SettingsEntry
                    creating = true
                    scope.launch {
                        val result = container.communityRepository.createInvite(
                            deployment,
                            channel.id,
                            CreateInviteRequest(),
                        )
                        creating = false
                        if (result is OperationResult.Success) {
                            createdCode = result.value.code
                            refresh()
                        }
                    }
                },
            )
        }

        SettingsSectionLabel("Active invites")
        SettingsCard {
            when {
                loading -> Text(
                    text = "Loading…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )

                invites.isEmpty() -> Text(
                    text = "No active invites.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )

                else -> invites.forEach { invite ->
                    val creator = snapshot?.users?.get(invite.creatorId)
                    SheetListItem(
                        title = invite.code,
                        subtitle = buildString {
                            append("by ${creator?.displayName ?: creator?.username ?: invite.creatorId}")
                            append(" · ${invite.uses} uses")
                            invite.maximumUses?.let { append(" / $it max") }
                        },
                        onClick = { clipboard.setText(AnnotatedString(invite.code)) },
                        trailing = {
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(invite.code))
                            }) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Copy invite code",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { revokingFor = invite }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Revoke invite",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    revokingFor?.let { invite ->
        AlertDialog(
            onDismissRequest = { revokingFor = null },
            confirmButton = {
                TextButton(onClick = {
                    revokingFor = null
                    scope.launch {
                        container.communityRepository.revokeInvite(deployment, invite.code)
                        refresh()
                    }
                }) {
                    Text("Revoke", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { revokingFor = null }) { Text("Cancel") }
            },
            title = { Text("Revoke invite") },
            text = { Text("Anyone using ${invite.code} will no longer be able to join with it.") },
        )
    }

    createdCode?.let { code ->
        AlertDialog(
            onDismissRequest = { createdCode = null },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(code))
                    createdCode = null
                }) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = { createdCode = null }) { Text("Done") }
            },
            title = { Text("Invite created") },
            text = { Text("Share this invite code: $code") },
        )
    }
}

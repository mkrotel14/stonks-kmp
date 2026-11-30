package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.model.UiServer
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import kotlinx.coroutines.launch

private data class RolePermissionEntry(val permission: Permission, val label: String)

private val ServerPermissions = listOf(
    RolePermissionEntry(Permission.MANAGE_SERVER, "Manage server"),
    RolePermissionEntry(Permission.MANAGE_CHANNEL, "Manage channels"),
    RolePermissionEntry(Permission.MANAGE_ROLE, "Manage roles"),
    RolePermissionEntry(Permission.MANAGE_PERMISSIONS, "Manage permissions"),
    RolePermissionEntry(Permission.KICK_MEMBERS, "Kick members"),
    RolePermissionEntry(Permission.BAN_MEMBERS, "Ban members"),
    RolePermissionEntry(Permission.TIMEOUT_MEMBERS, "Timeout members"),
    RolePermissionEntry(Permission.ASSIGN_ROLES, "Assign roles"),
    RolePermissionEntry(Permission.MANAGE_NICKNAMES, "Manage nicknames"),
    RolePermissionEntry(Permission.CHANGE_NICKNAME, "Change nickname"),
    RolePermissionEntry(Permission.CHANGE_AVATAR, "Change avatar"),
    RolePermissionEntry(Permission.REMOVE_AVATARS, "Remove avatars"),
    RolePermissionEntry(Permission.MANAGE_MESSAGES, "Manage messages"),
    RolePermissionEntry(Permission.INVITE_OTHERS, "Invite others"),
    RolePermissionEntry(Permission.MENTION_EVERYONE, "Mention everyone"),
    RolePermissionEntry(Permission.MENTION_ROLES, "Mention roles"),
    RolePermissionEntry(Permission.MUTE_MEMBERS, "Mute members (voice)"),
    RolePermissionEntry(Permission.DEAFEN_MEMBERS, "Deafen members (voice)"),
    RolePermissionEntry(Permission.MOVE_MEMBERS, "Move members (voice)"),
    RolePermissionEntry(Permission.VIEW_AUDIT_LOGS, "View audit log"),
)

private val RoleColours = listOf(
    "#ED4245", "#F47FFF", "#9F59EF", "#5765F2",
    "#3BA55D", "#FAA81A", "#F3CB8E", "#B7BDFC", "#FFFFFF",
)

/** Server role management: list, create, edit identity + permissions, delete. */
@Composable
fun RolesScreen(
    deployment: Deployment,
    container: AppContainer,
    server: UiServer,
    onBack: () -> Unit,
) {
    val snapshot by container.gatewayRepository.snapshot.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editingRoleId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }

    val roles = snapshot?.servers?.get(server.id)?.roles?.values
        ?.sortedWith(compareBy({ it.rank ?: Long.MAX_VALUE }, { it.name.lowercase() }))
        ?: emptyList()

    val editingRole = editingRoleId?.let { id -> roles.firstOrNull { it.id == id } }

    if (editingRole != null) {
        RoleEditorScreen(
            role = editingRole,
            deployment = deployment,
            container = container,
            serverId = server.id,
            onBack = { editingRoleId = null },
        )
        return
    }

    SettingsScaffold(title = "Roles", onBack = onBack) {
        SettingsHeader(title = server.name, subtitle = "${roles.size} roles")

        SettingsSectionLabel("Create")
        SettingsCard {
            SettingsEntry(
                label = "Create role",
                icon = Icons.Default.Add,
                onClick = { creating = true },
            )
        }

        SettingsSectionLabel("Roles")
        SettingsCard {
            if (roles.isEmpty()) {
                Text(
                    text = "No roles yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                roles.forEach { role ->
                    SheetListItem(
                        title = role.name,
                        subtitle = when {
                            role.hoist -> "Hoisted"
                            else -> null
                        },
                        onClick = { editingRoleId = role.id },
                        leading = {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(
                                        roleColour(role.colour)
                                            ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                        CircleShape,
                                    ),
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            confirmButton = {
                TextButton(
                    enabled = createName.isNotBlank(),
                    onClick = {
                        val name = createName.trim()
                        creating = false
                        createName = ""
                        scope.launch {
                            val result = container.communityRepository.createRole(
                                deployment,
                                server.id,
                                RoleCreateRequest(name),
                            )
                            if (result is OperationResult.Success) {
                                editingRoleId = result.value.roleId
                            }
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { creating = false }) { Text("Cancel") }
            },
            title = { Text("Create role") },
            text = {
                BasicTextField(
                    value = createName,
                    onValueChange = { createName = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    RoundedCornerShape(12.dp),
                                )
                                .padding(12.dp),
                        ) {
                            if (createName.isEmpty()) {
                                Text(
                                    text = "Role name",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
            },
        )
    }
}

@Composable
private fun RoleEditorScreen(
    role: Role,
    deployment: Deployment,
    container: AppContainer,
    serverId: String,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(role.id) { mutableStateOf(role.name) }
    var colour by remember(role.id) { mutableStateOf(role.colour) }
    var hoist by remember(role.id) { mutableStateOf(role.hoist) }
    var allow by remember(role.id) { mutableLongStateOf(role.permissions.allow) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    SettingsScaffold(title = "Edit role", onBack = onBack) {
        SettingsSectionLabel("Identity")
        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) {
                                Text(
                                    text = "Role name",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Colour",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp),
                )
                RoleColours.forEach { hex ->
                    val parsed = parseRoleColour(hex)
                    Box(
                        modifier = Modifier
                            .padding(3.dp)
                            .size(26.dp)
                            .background(parsed, CircleShape)
                            .border(
                                width = if (colour.equals(hex, ignoreCase = true)) 2.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                            )
                            .clickable {
                                colour = if (colour.equals(hex, ignoreCase = true)) null else hex
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (colour.equals(hex, ignoreCase = true)) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = Color(0xFF1A1C22),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            SettingsToggle(
                label = "Hoist",
                icon = Icons.Default.Add,
                checked = hoist,
                onCheckedChange = { hoist = it },
                subtitle = "Show members with this role in their own group",
            )
        }

        SettingsSectionLabel("Permissions")
        SettingsCard {
            ServerPermissions.forEach { entry ->
                val granted = allow and entry.permission.mask != 0L
                SheetListItem(
                    title = entry.label,
                    onClick = { allow = allow xor entry.permission.mask },
                    trailing = {
                        androidx.compose.material3.Switch(
                            checked = granted,
                            onCheckedChange = { allow = allow xor entry.permission.mask },
                        )
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                saving = true
                scope.launch {
                    container.communityRepository.updateRole(
                        deployment,
                        serverId,
                        role.id,
                        RoleUpdateRequest(
                            name = FieldUpdate.Set(name.trim().ifBlank { role.name }),
                            colour = colour?.let { FieldUpdate.Set(it) } ?: FieldUpdate.Clear,
                            hoist = FieldUpdate.Set(hoist),
                        ),
                    )
                    container.communityRepository.setRolePermissions(
                        deployment,
                        serverId,
                        SetRolePermissionsRequest(role.id, PermissionOverride(allow = allow, deny = 0)),
                    )
                    saving = false
                    onBack()
                }
            },
            enabled = !saving && name.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(if (saving) "Saving…" else "Save")
        }
        Spacer(Modifier.height(8.dp))
        SettingsEntry(
            label = "Delete role",
            icon = Icons.Default.Delete,
            onClick = { deleting = true },
            danger = true,
        )
        Spacer(Modifier.height(24.dp))
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch {
                        container.communityRepository.deleteRole(deployment, serverId, role.id)
                        onBack()
                    }
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text("Cancel") }
            },
            title = { Text("Delete role") },
            text = { Text("Members keep their other roles. This cannot be undone.") },
        )
    }
}

private fun parseRoleColour(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(Color(0xFF7C5CFC))

private fun roleColour(colour: String?): Color? = colour?.let {
    runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
}

package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import kotlinx.coroutines.launch

private data class ChannelPermissionEntry(val permission: Permission, val label: String)

private val TextPermissions = listOf(
    ChannelPermissionEntry(Permission.VIEW_CHANNEL, "View channel"),
    ChannelPermissionEntry(Permission.READ_MESSAGE_HISTORY, "Read message history"),
    ChannelPermissionEntry(Permission.SEND_MESSAGE, "Send messages"),
    ChannelPermissionEntry(Permission.MANAGE_MESSAGES, "Manage messages"),
    ChannelPermissionEntry(Permission.REACT, "React to messages"),
    ChannelPermissionEntry(Permission.SEND_EMBEDS, "Send embeds"),
    ChannelPermissionEntry(Permission.UPLOAD_FILES, "Upload files"),
    ChannelPermissionEntry(Permission.MENTION_EVERYONE, "Mention everyone"),
)

private val VoicePermissions = listOf(
    ChannelPermissionEntry(Permission.CONNECT, "Connect"),
    ChannelPermissionEntry(Permission.SPEAK, "Speak"),
    ChannelPermissionEntry(Permission.VIDEO, "Video"),
)

private val AdvancedPermissions = listOf(
    ChannelPermissionEntry(Permission.MANAGE_CHANNEL, "Manage channel"),
    ChannelPermissionEntry(Permission.INVITE_OTHERS, "Invite others"),
)

private enum class OverrideState { NEUTRAL, ALLOW, DENY }

private fun applyState(allow: Long, deny: Long, mask: Long, state: OverrideState): Pair<Long, Long> =
    when (state) {
        OverrideState.NEUTRAL -> (allow and mask.inv()) to (deny and mask.inv())
        OverrideState.ALLOW -> (allow or mask) to (deny and mask.inv())
        OverrideState.DENY -> (allow and mask.inv()) to (deny or mask)
    }

/**
 * Channel permission overrides, mirroring the desktop channel settings: one
 * card per override target — the default role plus one per server role. Each
 * card opens its own editor page (ChannelRolePermissionsScreen).
 */
@Composable
fun ChannelPermissionsScreen(
    deployment: Deployment,
    container: AppContainer,
    channel: UiChannel,
    onBack: () -> Unit,
    onOpenRole: (roleId: String?) -> Unit,
) {
    val snapshot by container.gatewayRepository.snapshot.collectAsStateWithLifecycle()

    val live = snapshot
    val serverId = live?.channels?.get(channel.id)?.serverId
    val roles = live?.servers?.get(serverId)?.roles?.values
        ?.sortedWith(compareBy({ it.rank ?: Long.MAX_VALUE }, { it.name.lowercase() }))
        ?: emptyList()

    SettingsScaffold(title = "Channel permissions", onBack = onBack) {
        SettingsHeader(title = channel.name, subtitle = "Permission overrides")

        SettingsSectionLabel("Default permissions")
        SettingsCard {
            OverrideTargetRow(
                title = "Default permissions",
                subtitle = "Applies to everyone",
                colour = null,
                onClick = { onOpenRole(null) },
            )
        }

        SettingsSectionLabel("Role overrides")
        SettingsCard {
            if (roles.isEmpty()) {
                Text(
                    text = "This server has no roles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                roles.forEach { role ->
                    OverrideTargetRow(
                        title = role.name,
                        subtitle = "Role override",
                        colour = role.colour,
                        onClick = { onOpenRole(role.id) },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun OverrideTargetRow(
    title: String,
    subtitle: String,
    colour: String?,
    onClick: () -> Unit,
) {
    SheetListItem(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        leading = {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(
                        colour?.let { parseOverrideColour(it) }
                            ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        CircleShape,
                    ),
            )
        },
        trailing = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

/**
 * Editor for one channel permission override: the default role ([roleId] null)
 * or a single server role. Every permission row carries an explicit
 * Allow / Neutral / Deny control like the desktop tri-state toggle, applied
 * immediately on selection.
 */
@Composable
fun ChannelRolePermissionsScreen(
    deployment: Deployment,
    container: AppContainer,
    channel: UiChannel,
    roleId: String?,
    onBack: () -> Unit,
) {
    val snapshot by container.gatewayRepository.snapshot.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val live = snapshot
    val liveChannel = live?.channels?.get(channel.id)
    val serverId = liveChannel?.serverId
    val role: Role? = roleId?.let { id -> live?.servers?.get(serverId)?.roles?.get(id) }
    val override = when {
        roleId == null -> liveChannel?.defaultPermissions
        else -> liveChannel?.rolePermissions?.get(roleId)
    } ?: PermissionOverride(0, 0)

    fun save(allow: Long, deny: Long) {
        scope.launch {
            if (roleId == null) {
                container.communityRepository.setChannelDefaultPermissions(
                    deployment,
                    channel.id,
                    PermissionOverride(allow, deny),
                )
            } else {
                container.communityRepository.setChannelRolePermissions(
                    deployment,
                    channel.id,
                    SetRolePermissionsRequest(roleId, PermissionOverride(allow, deny)),
                )
            }
        }
    }

    val title = role?.name ?: "Default permissions"
    SettingsScaffold(title = title, onBack = onBack) {
        SettingsHeader(
            title = channel.name,
            subtitle = if (roleId == null) "Applies to everyone" else "Role override",
        )

        listOf(
            "Text" to TextPermissions,
            "Voice" to VoicePermissions,
            "Advanced" to AdvancedPermissions,
        ).forEach { (groupLabel, entries) ->
            SettingsSectionLabel(groupLabel)
            SettingsCard {
                entries.forEach { entry ->
                    val state = when {
                        override.allow and entry.permission.mask != 0L -> OverrideState.ALLOW
                        override.deny and entry.permission.mask != 0L -> OverrideState.DENY
                        else -> OverrideState.NEUTRAL
                    }
                    SheetListItem(
                        title = entry.label,
                        onClick = { },
                        trailing = {
                            TriStateOverrideControl(
                                state = state,
                                onSelect = { next ->
                                    val (allow, deny) = applyState(
                                        override.allow,
                                        override.deny,
                                        entry.permission.mask,
                                        next,
                                    )
                                    save(allow, deny)
                                },
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TriStateOverrideControl(
    state: OverrideState,
    onSelect: (OverrideState) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        TriStateButton(
            selected = state == OverrideState.ALLOW,
            onClick = { onSelect(OverrideState.ALLOW) },
            contentDescription = "Allow",
        ) { tint ->
            Icon(Icons.Default.Check, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        TriStateButton(
            selected = state == OverrideState.NEUTRAL,
            onClick = { onSelect(OverrideState.NEUTRAL) },
            contentDescription = "Neutral",
        ) { tint ->
            Icon(Icons.Default.Remove, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        TriStateButton(
            selected = state == OverrideState.DENY,
            onClick = { onSelect(OverrideState.DENY) },
            contentDescription = "Deny",
        ) { tint ->
            Icon(Icons.Default.Block, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TriStateButton(
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    icon: @Composable (tint: Color) -> Unit,
) {
    val tint = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        icon(tint)
    }
}

private fun parseOverrideColour(colour: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(colour)) }
        .getOrDefault(Color(0xFFA7ABB6))

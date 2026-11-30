package com.rdxlabs.stonks.android.home.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import com.rdxlabs.stonks.android.home.ui.LocalBottomOverlayHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.home.model.UiProfile
import com.rdxlabs.stonks.android.home.ui.StonksAvatar
import kotlin.math.roundToInt

/**
 * Settings destinations, mirroring the desktop settings sidebar: a header
 * with the account (or server/channel) identity, then sectioned rows that
 * each open an individual page. Pages that are not implemented yet open the
 * placeholder screen instead of dead ends.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        val overlayPadding = with(LocalDensity.current) { LocalBottomOverlayHeight.current.toDp() }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = overlayPadding),
            content = content,
        )
    }
}

@Composable
fun SettingsHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StonksAvatar(title, avatarUrl, size = 56.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
}

/**
 * Bordered section card, mirroring the desktop settings panels: related
 * controls are grouped inside one rounded, outlined container so sections
 * read as distinct units instead of a flat row list.
 */
@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
            )
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(vertical = 4.dp),
        content = content,
    )
}

/** One selectable option inside a [SettingsAccordion]. */
class SettingsAccordionOption(
    val title: String,
    val subtitle: String?,
    val selected: Boolean,
    val onSelect: () -> Unit,
)

/**
 * Expandable setting row, matching the desktop accordion: the collapsed
 * header shows the current value; expanding reveals radio options.
 */
@Composable
fun SettingsAccordion(
    label: String,
    icon: ImageVector,
    valueLabel: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    options: List<SettingsAccordionOption>,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(12.dp),
                    )
                    .padding(vertical = 4.dp),
            ) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = option.onSelect)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (option.selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (option.selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            option.subtitle?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        RadioButton(selected = option.selected, onClick = option.onSelect)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsEntry(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
    selected: Boolean? = null,
) {
    SheetListItem(
        title = label,
        onClick = onClick,
        leading = {
            Icon(
                icon,
                contentDescription = null,
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    danger -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        },
        trailing = {
            when {
                selected != null -> RadioButton(
                    selected = selected,
                    onClick = onClick,
                )

                enabled -> Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )

                else -> Text(
                    text = "Soon",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }
        },
    )
}

@Composable
fun SettingsToggle(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    SheetListItem(
        title = label,
        subtitle = subtitle,
        onClick = { onCheckedChange(!checked) },
        leading = {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        },
    )
}

@Composable
fun SettingsSlider(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    range: ClosedFloatingPointRange<Float> = 0f..100f,
) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "$value%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = range,
        )
    }
}

@Composable
fun UserSettingsScreen(
    profile: UiProfile,
    version: String,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSessions: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenVoiceVideo: () -> Unit,
    onOpenSoundboard: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenPermissions: () -> Unit,
    onLogout: () -> Unit,
) {
    SettingsScaffold(title = "Settings", onBack = onBack) {
        SettingsHeader(
            title = profile.displayName,
            subtitle = "My account",
            avatarUrl = profile.avatarUrl,
        )

        SettingsSectionLabel("User settings")
        SettingsEntry("Account", Icons.Default.Person, onClick = onOpenAccount)
        SettingsEntry("Profile", Icons.Default.Face, onClick = onOpenProfile)
        SettingsEntry("Sessions", Icons.Default.Shield, onClick = onOpenSessions)

        SettingsSectionLabel("Client settings")
        SettingsEntry("Voice & Video", Icons.Default.Mic, onClick = onOpenVoiceVideo)
        SettingsEntry("Soundboard", Icons.Default.MusicNote, onClick = onOpenSoundboard)
        SettingsEntry("Appearance", Icons.Default.Palette, onClick = onOpenAppearance)
        SettingsEntry("Notifications", Icons.Default.Notifications, onClick = onOpenNotifications)
        SettingsEntry("Privacy", Icons.Default.Lock, onClick = onOpenPrivacy)
        SettingsEntry("Language", Icons.Default.Language, onClick = onOpenLanguage)
        SettingsEntry("App permissions", Icons.Default.Security, onClick = onOpenPermissions)

        Spacer(Modifier.height(16.dp))
        SettingsEntry(
            label = "Log out",
            icon = Icons.AutoMirrored.Filled.Logout,
            onClick = onLogout,
            danger = true,
        )

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Stonks Chat $version",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            text = "Native Stoat client",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ServerSettingsScreen(
    serverName: String,
    onBack: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenRoles: () -> Unit,
    onOpenInvites: () -> Unit,
) {
    SettingsScaffold(title = "Server settings", onBack = onBack) {
        SettingsHeader(title = serverName, subtitle = "Server settings")
        SettingsSectionLabel(serverName)
        SettingsEntry("Overview", Icons.Default.Info, onClick = onOpenOverview)
        SettingsEntry("Emojis", Icons.Default.EmojiEmotions, onClick = { }, enabled = false)
        SettingsEntry("Roles", Icons.Default.Flag, onClick = onOpenRoles)
        SettingsEntry("Invites", Icons.Outlined.MailOutline, onClick = onOpenInvites)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ChannelSettingsScreen(
    channelName: String,
    onBack: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenPermissions: () -> Unit,
) {
    SettingsScaffold(title = "Channel settings", onBack = onBack) {
        SettingsHeader(title = channelName, subtitle = "Channel settings")
        SettingsSectionLabel("Channel settings")
        SettingsEntry("Overview", Icons.Default.Info, onClick = onOpenOverview)
        SettingsEntry("Permissions", Icons.Default.Lock, onClick = onOpenPermissions)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun SettingsPlaceholderScreen(title: String, onBack: () -> Unit) {
    SettingsScaffold(title = title, onBack = onBack) {
        Spacer(Modifier.height(48.dp))
        Text(
            text = "This settings page is not implemented yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

package com.rdxlabs.stonks.android.home.ui.sheets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.design.components.StonksSheet
import com.rdxlabs.stonks.android.home.model.UiChannel

/**
 * Channel context actions, mirroring the desktop channel context menu.
 * Actions that need preferences or destructive confirmation stay disabled
 * until they are implemented.
 */
@Composable
fun ChannelActionsSheet(
    channel: UiChannel,
    onDismiss: () -> Unit,
    onCreateInvite: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    StonksSheet(onDismiss = onDismiss) {
        SheetHeader("#${channel.name}")
        SheetListItem(
            title = "Mute channel",
            subtitle = "Soon",
            onClick = { },
            leading = { SheetLeadingIcon(Icons.AutoMirrored.Filled.VolumeOff) },
        )
        SheetListItem(
            title = "Notifications",
            subtitle = "Soon",
            onClick = { },
            leading = { SheetLeadingIcon(Icons.Default.Notifications) },
        )
        SheetListItem(
            title = "Create invite",
            onClick = onCreateInvite,
            leading = { SheetLeadingIcon(Icons.Outlined.MailOutline) },
        )
        SheetListItem(
            title = "Open channel settings",
            onClick = onOpenSettings,
            leading = { SheetLeadingIcon(Icons.Default.Settings) },
        )
        SheetListItem(
            title = "Reset channel",
            subtitle = "Soon",
            onClick = { },
            leading = { SheetLeadingIcon(Icons.Default.RestartAlt) },
        )
        SheetListItem(
            title = "Delete channel",
            subtitle = "Soon",
            onClick = { },
            leading = { SheetLeadingIcon(Icons.Default.Delete) },
        )
        Spacer(Modifier.height(24.dp))
    }
}

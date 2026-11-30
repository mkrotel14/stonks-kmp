package com.rdxlabs.stonks.android.home.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.rdxlabs.stonks.android.navigation.MessagesTab
import com.rdxlabs.stonks.android.navigation.ServersTab
import com.rdxlabs.stonks.android.navigation.YouTab

/** Height in px of the floating bottom overlay (voice dock + nav pill), or 0 when hidden. */
val LocalBottomOverlayHeight = compositionLocalOf { 0 }

/**
 * Slot for the chat composer: chat screens register their composer here and
 * the home shell renders it inside the floating overlay stack, so composer,
 * voice dock, and nav pill are spaced by layout rather than measurement.
 */
val LocalComposerSlot = compositionLocalOf<androidx.compose.runtime.MutableState<(@Composable () -> Unit)?>?> {
    null
}

/**
 * Three-tab floating navigation pill: Messages, Servers, and You. Tab icons
 * never change meaning with context; the selected tab is always the tab whose
 * back stack owns the visible content, and only the selected tab shows its
 * label — unselected tabs stay icon-only.
 */
@Composable
fun FloatingHomeNavBar(
    currentTab: NavKey,
    onSelectTab: (NavKey) -> Unit,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.padding(bottom = 8.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingNavItem(
                selected = currentTab == MessagesTab,
                onClick = { onSelectTab(MessagesTab) },
                label = "Messages",
                contentDescription = "Messages",
            ) { tint ->
                Icon(
                    Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            FloatingNavItem(
                selected = currentTab == ServersTab,
                onClick = { onSelectTab(ServersTab) },
                label = "Servers",
                contentDescription = "Servers",
            ) { tint ->
                Icon(
                    Icons.Default.Dns,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            FloatingNavItem(
                selected = currentTab == YouTab,
                onClick = { onSelectTab(YouTab) },
                label = "You",
                contentDescription = "You",
            ) { _ ->
                avatar()
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    contentDescription: String,
    icon: @Composable (tint: androidx.compose.ui.graphics.Color) -> Unit,
) {
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    androidx.compose.ui.graphics.Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 14.dp else 11.dp, vertical = 5.dp)
            .defaultMinSize(minHeight = 32.dp)
            .semantics { this.contentDescription = contentDescription },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(tint)
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Row {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

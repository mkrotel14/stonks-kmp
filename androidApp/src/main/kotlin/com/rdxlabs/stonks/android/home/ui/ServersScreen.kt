package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.design.components.SheetSectionLabel
import com.rdxlabs.stonks.android.home.model.UiServer

/**
 * Servers tab root: the server list as a real destination. Tapping a server
 * pushes its channel list onto this tab's back stack. The create/join actions
 * absorbed from the dissolved entry page live at the top.
 */
@Composable
fun ServersScreen(
    servers: List<UiServer>,
    activeServerId: String?,
    onSelectServer: (UiServer) -> Unit,
    onCreateServer: () -> Unit,
    onJoinServer: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Servers",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        LazyColumn {
            item {
                SheetListItem(
                    title = "Create server",
                    onClick = onCreateServer,
                    leading = {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                SheetListItem(
                    title = "Join a server",
                    onClick = onJoinServer,
                    leading = {
                        Icon(
                            Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                Spacer(Modifier.height(6.dp))
                SheetSectionLabel("Servers")
            }
            items(servers, key = { it.id }) { server ->
                SheetListItem(
                    title = server.name,
                    subtitle = server.memberCount?.let { "$it members" }
                        ?: "${server.channelCount} channels",
                    highlighted = server.id == activeServerId,
                    onClick = { onSelectServer(server) },
                    leading = { StonksAvatar(server.name, server.iconUrl, size = 36.dp) },
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

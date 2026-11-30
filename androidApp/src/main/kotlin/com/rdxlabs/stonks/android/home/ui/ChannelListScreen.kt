package com.rdxlabs.stonks.android.home.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.StonksColors
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.android.home.model.UiChannelCategory
import com.rdxlabs.stonks.android.home.model.UiVoiceParticipant

/**
 * Pushed destination on the Servers tab: a server's channel list. Text
 * channels push the channel chat; voice channels only connect to voice.
 */
@Composable
fun ChannelListScreen(
    serverName: String,
    categories: List<UiChannelCategory>,
    activeChannelId: String?,
    connectedVoiceChannelId: String?,
    voiceParticipants: Map<String, List<UiVoiceParticipant>>,
    onBack: () -> Unit,
    onOpenMembers: () -> Unit,
    onSelectChannel: (UiChannel) -> Unit,
    onChannelActions: (UiChannel) -> Unit,
) {
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = serverName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenMembers) {
                Icon(
                    Icons.Default.Group,
                    contentDescription = "Members",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LazyColumn {
            categories.forEach { category ->
                val isCollapsed = collapsed[category.id] == true
                item(key = category.id) {
                    val rotation by animateFloatAsState(
                        targetValue = if (isCollapsed) -90f else 0f,
                        label = "category-arrow",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .clickable { collapsed[category.id] = !isCollapsed }
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isCollapsed) "Expand ${category.title}" else "Collapse ${category.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.rotate(rotation),
                        )
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (!isCollapsed) {
                    items(category.channels, key = { it.id }) { channel ->
                        Box(modifier = Modifier.padding(start = 12.dp)) {
                            SheetListItem(
                                title = channel.name,
                                highlighted = channel.id == activeChannelId,
                                subtleHighlighted = channel.id == connectedVoiceChannelId &&
                                    channel.id != activeChannelId,
                                onClick = { onSelectChannel(channel) },
                                onLongClick = { onChannelActions(channel) },
                                leading = {
                                    if (channel.voice) {
                                        Icon(
                                            Icons.Default.Headset,
                                            contentDescription = "Voice channel",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Tag,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                            )
                        }
                        voiceParticipants[channel.id].orEmpty().forEach { participant ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 52.dp, end = 20.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = if (participant.speaking) {
                                        Modifier.border(2.dp, StonksColors.Online, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                ) {
                                    StonksAvatar(
                                        participant.name,
                                        participant.avatarUrl,
                                        size = 22.dp,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = participant.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (participant.speaking) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

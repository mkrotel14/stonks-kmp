package com.rdxlabs.stonks.android.home.ui.sheets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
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
import com.rdxlabs.stonks.android.design.components.StonksSheet
import com.rdxlabs.stonks.android.home.model.UiMemberGroup
import com.rdxlabs.stonks.android.home.ui.StonksAvatar

@Composable
fun MembersSheet(
    serverName: String,
    groups: List<UiMemberGroup>,
    onDismiss: () -> Unit,
) {
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }

    StonksSheet(onDismiss = onDismiss) {
        SheetHeader("Members — $serverName")
        LazyColumn {
            groups.forEach { group ->
                val isCollapsed = collapsed[group.id] == true
                item(key = group.id) {
                    val rotation by animateFloatAsState(
                        targetValue = if (isCollapsed) -90f else 0f,
                        label = "group-arrow",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { collapsed[group.id] = !isCollapsed }
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isCollapsed) "Expand ${group.title}" else "Collapse ${group.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.rotate(rotation),
                        )
                        Text(
                            text = "${group.title} — ${group.members.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (!isCollapsed) {
                    items(group.members, key = { it.id }) { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                StonksAvatar(member.name, member.avatarUrl, size = 36.dp)
                                OnlineDot(
                                    online = member.online,
                                    presence = member.presence,
                                    modifier = Modifier.align(Alignment.BottomEnd),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (resolvePresence(member.online, member.presence) != PresenceState.OFFLINE) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (member.bot) BotBadge()
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

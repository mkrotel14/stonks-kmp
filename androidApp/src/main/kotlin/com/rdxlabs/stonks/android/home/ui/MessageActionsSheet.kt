package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Markunread
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.components.StonksSheet
import com.rdxlabs.stonks.android.home.model.UiChatMessage

private val QUICK_REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🔥")

/**
 * Message actions sheet, mirroring the desktop context menu: quick reactions
 * on top, then Reply / Mark as unread / Copy text, moderation and own-message
 * actions, and Copy link / Copy ID. Destructive entries use the theme error
 * color, matching the desktop danger token.
 */
@Composable
fun MessageActionsSheet(
    message: UiChatMessage,
    canManageMessages: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onMarkUnread: () -> Unit,
    onCopyText: () -> Unit,
    onReact: (String) -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyId: () -> Unit,
) {
    StonksSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            QUICK_REACTIONS.forEach { emoji ->
                Text(
                    text = emoji,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onReact(emoji)
                            onDismiss()
                        }
                        .padding(8.dp),
                )
            }
        }
        LazyColumn {
            item {
                ActionRow("Reply", Icons.AutoMirrored.Filled.Reply) {
                    onReply()
                    onDismiss()
                }
            }
            item {
                ActionRow("Mark as unread", Icons.Default.Markunread) {
                    onMarkUnread()
                    onDismiss()
                }
            }
            if (message.text.isNotBlank()) {
                item {
                    ActionRow("Copy text", Icons.Default.ContentCopy) {
                        onCopyText()
                        onDismiss()
                    }
                }
            }
            if (canManageMessages) {
                item {
                    ActionRow(
                        if (message.pinned) "Unpin message" else "Pin message",
                        Icons.Default.PushPin,
                    ) {
                        onTogglePin()
                        onDismiss()
                    }
                }
            }
            if (message.mine) {
                item {
                    ActionRow("Edit message", Icons.Default.Edit) {
                        onEdit()
                        onDismiss()
                    }
                }
            }
            if (message.mine || canManageMessages) {
                item {
                    ActionRow(
                        "Delete message",
                        Icons.Default.Delete,
                        tint = MaterialTheme.colorScheme.error,
                    ) {
                        onDelete()
                        onDismiss()
                    }
                }
            }
            item {
                ActionRow("Copy message link", Icons.Default.Link) {
                    onCopyLink()
                    onDismiss()
                }
            }
            item {
                ActionRow("Copy message ID", Icons.Default.BookmarkBorder) {
                    onCopyId()
                    onDismiss()
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (tint == MaterialTheme.colorScheme.error) FontWeight.SemiBold else FontWeight.Normal,
            color = tint,
        )
    }
}

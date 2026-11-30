package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.home.model.ChatTimelineItem
import com.rdxlabs.stonks.android.home.model.UiAttachment
import com.rdxlabs.stonks.android.home.model.UiChatMessage
import com.rdxlabs.stonks.android.home.model.buildChatTimeline
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.TimeFormat
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Day-separated, author-grouped message list shared by channel and DM
 * screens. Keeps the view pinned to the latest message only while the user
 * is already near the bottom; otherwise a "Jump to latest" pill appears.
 */
@Composable
fun ChatTimeline(
    messages: List<UiChatMessage>,
    editingId: String?,
    onDoubleTapMessage: (UiChatMessage) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    compact: Boolean = false,
    timeFormat: TimeFormat = TimeFormat.TWENTY_FOUR_HOUR,
    reducedMotion: Boolean = false,
    onImageClick: (UiAttachment) -> Unit = {},
    canManageMessages: Boolean = false,
    onReply: (UiChatMessage) -> Unit = {},
    onEditMessage: (UiChatMessage) -> Unit = {},
    onDeleteMessage: (UiChatMessage) -> Unit = {},
    onLoadOlder: () -> Unit = {},
    unreadDividerBeforeId: String? = null,
    onToggleReaction: (UiChatMessage, String) -> Unit = { _, _ -> },
) {
    val timeline = remember(messages) { buildChatTimeline(messages) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index -> if (index <= 1) onLoadOlder() }
    }

    val nearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= info.totalItemsCount - 3
        }
    }

    var didInitialScroll by remember { mutableStateOf(false) }
    LaunchedEffect(timeline.size) {
        if (timeline.isEmpty()) return@LaunchedEffect
        if (!didInitialScroll) {
            listState.scrollToItem(timeline.size - 1)
            didInitialScroll = true
        } else if (nearBottom) {
            if (reducedMotion) {
                listState.scrollToItem(timeline.size - 1)
            } else {
                listState.animateScrollToItem(timeline.size - 1)
            }
        }
    }

    Box(modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            items(
                items = timeline,
                key = { it.key },
                contentType = {
                    when (it) {
                        is ChatTimelineItem.DateSeparator -> "day"
                        is ChatTimelineItem.Entry -> "message"
                    }
                },
            ) { item ->
                when (item) {
                    is ChatTimelineItem.DateSeparator -> DateSeparatorRow(item.label)
                    is ChatTimelineItem.Entry -> Column {
                        if (item.message.id == unreadDividerBeforeId) {
                            NewMessagesDividerRow()
                        }
                        SwipeableMessageBox(
                            rightAction = if (item.message.mine) {
                                MessageSwipeAction.EDIT
                            } else {
                                MessageSwipeAction.REPLY
                            },
                            deleteEnabled = item.message.mine || canManageMessages,
                            onSwipeRight = {
                                if (item.message.mine) {
                                    onEditMessage(item.message)
                                } else {
                                    onReply(item.message)
                                }
                            },
                            onDelete = { onDeleteMessage(item.message) },
                        ) {
                            ChatMessageRow(
                                message = item.message,
                                grouped = item.grouped,
                                highlighted = editingId == item.message.id,
                                compact = compact,
                                timeFormat = timeFormat,
                                onImageClick = onImageClick,
                                onDoubleTap = { onDoubleTapMessage(item.message) },
                                onToggleReaction = { emoji -> onToggleReaction(item.message, emoji) },
                            )
                        }
                    }
                }
            }
        }

        if (!nearBottom && didInitialScroll) {
            JumpToLatestPill(
                onClick = {
                    scope.launch {
                        if (reducedMotion) {
                            listState.scrollToItem(timeline.size - 1)
                        } else {
                            listState.animateScrollToItem(timeline.size - 1)
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp,
                    ),
            )
        }
    }
}

@Composable
private fun DateSeparatorRow(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = label.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun JumpToLatestPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Jump to latest",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(16.dp),
            )
        }
    }
}

@Composable
private fun ReplyReferenceRow(message: UiChatMessage, modifier: Modifier = Modifier) {
    Row(modifier = modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.AutoMirrored.Filled.Reply,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = (message.replyToAuthor ?: "Original message") +
                (message.replyToSnippet?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewMessagesDividerRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
        )
        Text(
            text = "NEW MESSAGES",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun ReactionChipsRow(
    message: UiChatMessage,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (message.reactions.isEmpty()) return
    Row(modifier = modifier.padding(top = 4.dp)) {
        message.reactions.forEach { reaction ->
            Surface(
                onClick = { onToggle(reaction.emoji) },
                shape = RoundedCornerShape(12.dp),
                color = if (reaction.mine) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.padding(end = 6.dp),
            ) {
                Text(
                    text = "${reaction.emoji} ${reaction.count}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (reaction.mine) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: UiChatMessage,
    grouped: Boolean,
    highlighted: Boolean,
    compact: Boolean,
    timeFormat: TimeFormat,
    onImageClick: (UiAttachment) -> Unit,
    onDoubleTap: () -> Unit,
    onToggleReaction: (String) -> Unit,
) {
    val gesture = Modifier.pointerInput(message.id) {
        detectTapGestures(onDoubleTap = { onDoubleTap() })
    }
    if (compact) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(gesture)
                .padding(horizontal = 16.dp, vertical = 1.dp),
        ) {
            Text(
                text = messageTimeLabel(message.timestampMs, timeFormat),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .width(52.dp)
                    .padding(top = 3.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                if (message.replyToId != null) {
                    ReplyReferenceRow(message)
                }
                if (!grouped) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = message.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (message.mine) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        if (highlighted) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "editing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (message.text.isNotEmpty()) {
                    MarkdownText(text = message.text)
                }
                if (message.attachments.isNotEmpty() || message.embeds.isNotEmpty()) {
                    MessageContentExtras(
                        attachments = message.attachments,
                        embeds = message.embeds,
                        modifier = Modifier.padding(top = 2.dp),
                        onImageClick = onImageClick,
                    )
                }
                ReactionChipsRow(message, onToggleReaction)
            }
        }
        return
    }
    if (grouped) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(gesture)
                .padding(start = 68.dp, end = 16.dp, top = 1.dp, bottom = 1.dp),
        ) {
            if (message.replyToId != null) {
                ReplyReferenceRow(message)
            }
            if (message.text.isNotEmpty()) {
                MarkdownText(text = message.text)
            }
            if (message.attachments.isNotEmpty() || message.embeds.isNotEmpty()) {
                MessageContentExtras(
                    attachments = message.attachments,
                    embeds = message.embeds,
                    modifier = Modifier.padding(top = 4.dp),
                    onImageClick = onImageClick,
                )
            }
            ReactionChipsRow(message, onToggleReaction)
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(gesture)
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp, bottom = 2.dp),
    ) {
        StonksAvatar(message.authorName, message.authorAvatarUrl, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = message.authorName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (message.mine) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                message.pronouns?.takeIf { it.isNotBlank() }?.let { pronouns ->
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pronouns,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = messageTimestampLabel(message.timestampMs, timeFormat),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (highlighted) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "editing",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (message.replyToId != null) {
                ReplyReferenceRow(message)
            }
            if (message.text.isNotEmpty()) {
                MarkdownText(text = message.text)
            }
            if (message.attachments.isNotEmpty() || message.embeds.isNotEmpty()) {
                MessageContentExtras(
                    attachments = message.attachments,
                    embeds = message.embeds,
                    modifier = Modifier.padding(top = 6.dp),
                    onImageClick = onImageClick,
                )
            }
            ReactionChipsRow(message, onToggleReaction)
        }
    }
}

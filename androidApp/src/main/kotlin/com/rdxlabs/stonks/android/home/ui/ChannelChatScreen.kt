package com.rdxlabs.stonks.android.home.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.design.components.SheetListItem
import com.rdxlabs.stonks.android.design.components.StonksSheet
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.android.home.model.UiChannelCategory
import com.rdxlabs.stonks.android.home.presentation.ConversationViewModel
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

/**
 * Server channel conversation backed by the live messaging API. Members open
 * from the header action. Swipe right on a message for the contextual quick
 * action (reply on others' messages, edit on own), swipe left to delete when
 * permitted, and double-tap for the full actions sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelChatScreen(
    deployment: Deployment,
    container: AppContainer,
    currentUserId: String,
    serverId: String,
    serverName: String,
    channelId: String,
    channelName: String,
    categories: List<UiChannelCategory>,
    onSelectChannel: (UiChannel) -> Unit,
    onOpenMembers: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ConversationViewModel = viewModel(
        key = channelId,
        factory = viewModelFactory {
            initializer {
                ConversationViewModel(
                    deployment = deployment,
                    channelId = channelId,
                    currentUserId = currentUserId,
                    messagingRepository = container.messagingRepository,
                    gatewayRepository = container.gatewayRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val preferences by container.clientPreferences.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<EditingMessage?>(null) }
    var replyingTo by remember { mutableStateOf<ReplyingMessage?>(null) }
    var actionsFor by remember { mutableStateOf<com.rdxlabs.stonks.android.home.model.UiChatMessage?>(null) }
    var deletingFor by remember { mutableStateOf<com.rdxlabs.stonks.android.home.model.UiChatMessage?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showPinned by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showChannelPicker by remember { mutableStateOf(false) }
    var viewingImage by remember { mutableStateOf<com.rdxlabs.stonks.android.home.model.UiAttachment?>(null) }
    val clipboard = LocalClipboardManager.current

    val overlayHeight = LocalBottomOverlayHeight.current
    val density = LocalDensity.current
    val overlayPadding = with(density) { overlayHeight.toDp() }

    val composerSlot = LocalComposerSlot.current
    val gatewaySnapshot by container.gatewayRepository.snapshot.collectAsStateWithLifecycle()
    var directoryMembers by remember { mutableStateOf<List<MentionOption>?>(null) }
    LaunchedEffect(serverId) {
        val result = container.communityRepository.listMembers(deployment, serverId)
        if (result is com.rdxlabs.stonks.core.error.OperationResult.Success) {
            directoryMembers = result.value.entries.mapNotNull { entry ->
                com.rdxlabs.stonks.android.home.model.MediaUrls.let { urls ->
                    MentionOption(
                        id = entry.user.id,
                        displayName = entry.member.nickname
                            ?: entry.user.displayName
                            ?: entry.user.username,
                        username = entry.user.username +
                            (entry.user.discriminator?.let { "#$it" } ?: ""),
                        avatarUrl = urls.avatar(
                            deployment,
                            entry.user.id,
                            entry.member.avatar ?: entry.user.avatar,
                        ),
                    )
                }
            }
        }
    }
    DisposableEffect(composerSlot) {
        val content: @Composable () -> Unit = {
            Column {
                val mentionOptions = directoryMembers ?: gatewaySnapshot?.let { snap ->
                    snap.members.filterKeys { it.serverId == serverId }.values.mapNotNull { member ->
                        snap.users[member.id.userId]?.let { user ->
                            MentionOption(
                                id = user.id,
                                displayName = member.nickname
                                    ?: user.displayName
                                    ?: user.username,
                                username = user.username +
                                    (user.discriminator?.let { "#$it" } ?: ""),
                                avatarUrl = com.rdxlabs.stonks.android.home.model.MediaUrls.avatar(
                                    deployment,
                                    user.id,
                                    member.avatar ?: user.avatar,
                                ),
                            )
                        }
                    }
                } ?: emptyList()
                val query = trailingMentionQuery(draft)
                if (query != null) {
                    MentionAutocompletePopup(
                        query = query,
                        members = mentionOptions,
                        onSelect = { option -> draft = applyMention(draft, option.insertText) },
                    )
                }
                MessageComposer(
                draft = draft,
                onDraftChanged = { draft = it },
                placeholder = "Message #$channelName",
                editing = editing,
                onCancelEdit = {
                    editing = null
                    draft = ""
                },
                replying = replyingTo,
                onCancelReply = { replyingTo = null },
                onSend = {
                    val text = resolveMentions(draft.trim(), mentionOptions)
                    if (text.isEmpty()) return@MessageComposer
                    val current = editing
                    if (current != null) {
                        viewModel.edit(current.id, text)
                        editing = null
                    } else {
                        viewModel.send(text, replyToId = replyingTo?.id)
                        replyingTo = null
                    }
                    draft = ""
                },
            )
            }
        }
        composerSlot?.value = content
        onDispose {
            if (composerSlot?.value === content) composerSlot.value = null
        }
    }

    val visibleMessages = remember(state.messages, searchQuery) {
        if (searchQuery.isBlank()) {
            state.messages
        } else {
            state.messages.filter { it.text.contains(searchQuery, ignoreCase = true) }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (searching) {
                                TextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text(
                                            text = "Search #$channelName",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showChannelPicker = true }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "#",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = channelName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Browse channels in $serverName",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (searching) {
                            IconButton(onClick = {
                                searching = false
                                searchQuery = ""
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Close search")
                            }
                        } else {
                            IconButton(onClick = { searching = true }) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { showPinned = true }) {
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = "Pinned messages",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onOpenMembers) {
                                Icon(
                                    Icons.Default.Group,
                                    contentDescription = "Members",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                IconButton(onClick = { showOverflow = true }) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "More options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflow,
                                    onDismissRequest = { showOverflow = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Channel settings") },
                                        onClick = {
                                            showOverflow = false
                                            onOpenChannelSettings()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Server settings") },
                                        onClick = {
                                            showOverflow = false
                                            onOpenServerSettings()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                when {
                    state.loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }

                    state.errorMessage != null -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    else -> ChatTimeline(
                        messages = visibleMessages,
                        editingId = editing?.id,
                        onDoubleTapMessage = { message -> actionsFor = message },
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            top = 8.dp,
                            bottom = overlayPadding + 20.dp,
                        ),
                        compact = preferences.appearance.compactMode,
                        timeFormat = preferences.localization.timeFormat,
                        reducedMotion = preferences.appearance.reducedMotion,
                        onImageClick = { viewingImage = it },
                        canManageMessages = state.canManageMessages,
                        onReply = { message ->
                            replyingTo = ReplyingMessage(message.id, message.authorName)
                        },
                        onEditMessage = { message ->
                            editing = EditingMessage(message.id, message.text)
                            draft = message.text
                        },
                        onDeleteMessage = { message -> deletingFor = message },
                        onLoadOlder = viewModel::loadOlder,
                        unreadDividerBeforeId = state.firstUnreadMessageId,
                        onToggleReaction = { message, emoji ->
                            val mine = message.reactions.firstOrNull { it.emoji == emoji }?.mine == true
                            viewModel.toggleReaction(message.id, emoji, mine)
                        },
                    )
                }
            }
        }
    }

    viewingImage?.let { attachment ->
        ImageViewerDialog(
            attachment = attachment,
            onDismiss = { viewingImage = null },
        )
    }

    actionsFor?.let { message ->
        val base = deployment.url.trimEnd('/')
        MessageActionsSheet(
            message = message,
            canManageMessages = state.canManageMessages,
            onDismiss = { actionsFor = null },
            onReply = { replyingTo = ReplyingMessage(message.id, message.authorName) },
            onMarkUnread = { viewModel.markUnread(message.id) },
            onCopyText = { clipboard.setText(AnnotatedString(message.text)) },
            onReact = { emoji -> viewModel.react(message.id, emoji) },
            onTogglePin = { viewModel.togglePin(message.id, !message.pinned) },
            onEdit = {
                editing = EditingMessage(message.id, message.text)
                draft = message.text
            },
            onDelete = { deletingFor = message },
            onCopyLink = {
                clipboard.setText(
                    AnnotatedString(
                        "$base/server/$serverId/channel/$channelId/${message.id}",
                    ),
                )
            },
            onCopyId = { clipboard.setText(AnnotatedString(message.id)) },
        )
    }

    deletingFor?.let { message ->
        AlertDialog(
            onDismissRequest = { deletingFor = null },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(message.id)
                    deletingFor = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFor = null }) { Text("Cancel") }
            },
            title = { Text("Delete message") },
            text = { Text("This cannot be undone.") },
        )
    }

    if (showChannelPicker) {
        StonksSheet(onDismiss = { showChannelPicker = false }) {
            Text(
                text = serverName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn {
                categories.forEach { category ->
                    item(key = "picker-category-${category.id}") {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    items(category.channels, key = { "picker-${it.id}" }) { channel ->
                        Box(modifier = Modifier.padding(start = 12.dp)) {
                            SheetListItem(
                                title = channel.name,
                                highlighted = channel.id == channelId,
                                onClick = {
                                    showChannelPicker = false
                                    if (channel.id != channelId) onSelectChannel(channel)
                                },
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
                    }
                }
            }
            Spacer(Modifier.padding(12.dp))
        }
    }

    if (showPinned) {
        val pinned = state.messages.filter { it.pinned }
        StonksSheet(onDismiss = { showPinned = false }) {
            Text(
                text = "Pinned messages",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (pinned.isEmpty()) {
                Text(
                    text = "No pinned messages in the last ${state.messages.size} loaded messages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            } else {
                LazyColumn {
                    items(pinned, key = { it.id }) { message ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "${message.authorName} · ${message.timestampLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MarkdownText(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.padding(12.dp))
        }
    }
}

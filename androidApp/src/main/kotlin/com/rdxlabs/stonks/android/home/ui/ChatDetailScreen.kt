package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.model.UiConversation
import com.rdxlabs.stonks.android.home.presentation.ConversationViewModel
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

/** Direct-message conversation backed by the live messaging API. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    deployment: Deployment,
    container: AppContainer,
    currentUserId: String,
    conversation: UiConversation,
    onBack: () -> Unit,
) {
    val viewModel: ConversationViewModel = viewModel(
        key = conversation.id,
        factory = viewModelFactory {
            initializer {
                ConversationViewModel(
                    deployment = deployment,
                    channelId = conversation.id,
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
    var viewingImage by remember { mutableStateOf<com.rdxlabs.stonks.android.home.model.UiAttachment?>(null) }
    val clipboard = LocalClipboardManager.current

    val overlayHeight = LocalBottomOverlayHeight.current
    val density = LocalDensity.current
    val overlayPadding = with(density) { overlayHeight.toDp() }

    val composerSlot = LocalComposerSlot.current
    val gatewaySnapshot by container.gatewayRepository.snapshot.collectAsStateWithLifecycle()
    DisposableEffect(composerSlot) {
        val content: @Composable () -> Unit = {
            Column {
                val mentionOptions = gatewaySnapshot?.let { snap ->
                    snap.channels[conversation.id]?.recipientIds.orEmpty().mapNotNull { userId ->
                        snap.users[userId]?.let { user ->
                            MentionOption(
                                id = user.id,
                                displayName = user.displayName ?: user.username,
                                username = user.username +
                                    (user.discriminator?.let { "#$it" } ?: ""),
                                avatarUrl = com.rdxlabs.stonks.android.home.model.MediaUrls.avatar(
                                    deployment,
                                    user.id,
                                    user.avatar,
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
                placeholder = "Message ${conversation.name}",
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
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.width(2.dp))
                    StonksAvatar(conversation.name, conversation.avatarUrl, size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = conversation.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                    messages = state.messages,
                    editingId = editing?.id,
                    onDoubleTapMessage = { message -> actionsFor = message },
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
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
                    AnnotatedString("$base/channel/${conversation.id}/${message.id}"),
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
}

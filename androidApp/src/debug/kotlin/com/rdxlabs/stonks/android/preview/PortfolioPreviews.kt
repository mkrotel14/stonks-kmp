package com.rdxlabs.stonks.android.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.StonksTheme
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.android.home.model.UiChannelCategory
import com.rdxlabs.stonks.android.home.model.UiChatMessage
import com.rdxlabs.stonks.android.home.model.UiConversation
import com.rdxlabs.stonks.android.home.model.UiReaction
import com.rdxlabs.stonks.android.home.model.UiVoiceParticipant
import com.rdxlabs.stonks.android.home.ui.ChannelListScreen
import com.rdxlabs.stonks.android.home.ui.ChatTimeline
import com.rdxlabs.stonks.android.home.ui.ConversationsScreen
import com.rdxlabs.stonks.android.home.ui.MessageComposer
import com.rdxlabs.stonks.android.home.ui.MusicNowPlayingCard
import com.rdxlabs.stonks.android.home.ui.VoiceDock
import com.rdxlabs.stonks.android.voice.MusicPlaybackState
import com.rdxlabs.stonks.android.voice.VoiceSessionPhase
import com.rdxlabs.stonks.android.voice.VoiceSessionState

private const val listeningRoom = "Listening Room"
private val listeners = listOf(
    UiVoiceParticipant("mara", "Mara Vale"),
    UiVoiceParticipant("sam", "Sam Brooks", speaking = true),
    UiVoiceParticipant("jules", "Jules Park"),
)

@Preview(name = "Portfolio: messages", widthDp = 393, heightDp = 800)
@Composable
fun PortfolioMessagesPreview() {
    PortfolioScreen {
        ConversationsScreen(
            conversations = listOf(
                UiConversation("mara", "Mara Vale", "I added the two new illustrations.", "12:42", 2),
                UiConversation("studio", "Studio Crew", "Alex: The demo is ready for a look.", "12:21"),
                UiConversation("alex", "Alex Lin", "That layout feels much better.", "11:58"),
                UiConversation("sam", "Sam Brooks", "I’ll bring the playlist for Friday.", "11:15"),
                UiConversation("jules", "Jules Park", "Thanks for testing the update!", "10:52"),
                UiConversation("noor", "Noor Reed", "The notes are in the project channel.", "Yesterday"),
                UiConversation("river", "River Chen", "See you at the next listening party.", "Yesterday"),
            ),
            friends = emptyList(),
            onOpenConversation = {},
        )
    }
}

@Preview(name = "Portfolio: channels", widthDp = 393, heightDp = 800)
@Composable
fun PortfolioChannelsPreview() {
    PortfolioScreen {
        Column {
            Box(Modifier.weight(1f)) {
                PortfolioChannelList()
            }
            MusicNowPlayingCard(
                state = MusicPlaybackState(
                    sessionId = "studio-listening-party",
                    revision = 1,
                    active = true,
                    currentItemId = "after-hours",
                    title = "After Hours",
                    artist = "Studio Crew",
                    artworkUrl = null,
                    paused = false,
                    loading = false,
                    playbackEpoch = 1,
                    elapsedSeconds = 82,
                    durationSeconds = 216,
                ),
                onControl = {},
                onSeek = {},
            )
            VoiceDock(
                state = VoiceSessionState(
                    phase = VoiceSessionPhase.CONNECTED,
                    channelId = listeningRoom,
                    channelName = listeningRoom,
                    remoteParticipants = 2,
                ),
                participants = listeners,
                onToggleCamera = {},
                onToggleScreenShare = {},
                onOpenSoundboard = {},
                onToggleMute = {},
                onToggleDeafen = {},
                onDisconnect = {},
            )
        }
    }
}

@Composable
private fun PortfolioChannelList() {
    ChannelListScreen(
        serverName = "Studio Crew",
        categories = listOf(
            UiChannelCategory(
                id = "studio",
                title = "Studio",
                channels = listOf("welcome", "general", "work-in-progress", "show-and-tell")
                    .map { UiChannel(it, it) },
            ),
            UiChannelCategory(
                id = "voice",
                title = "Voice",
                channels = listOf("The Workshop", listeningRoom, "Coffee Break")
                    .map { UiChannel(it, it, voice = true) },
            ),
        ),
        activeChannelId = "work-in-progress",
        connectedVoiceChannelId = listeningRoom,
        voiceParticipants = mapOf(listeningRoom to listeners),
        onBack = {},
        onOpenMembers = {},
        onSelectChannel = {},
        onChannelActions = {},
    )
}

@Preview(name = "Portfolio: conversation", widthDp = 393, heightDp = 800)
@Composable
fun PortfolioConversationPreview() {
    PortfolioScreen {
        Column {
            Text(
                text = "# work-in-progress",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            ChatTimeline(
                messages = listOf(
                    studioMessage("1", "mara", "Mara Vale", "The first pass of the new project page is ready to review.", 21),
                    studioMessage("2", "alex", "Alex Lin", "The illustrations look great together. Can we give the first one a bit more room?", 23),
                    studioMessage("3", "jules", "Jules Park", "I tried it on a smaller screen. Everything fits, including the longer labels.", 25),
                    studioMessage("4", "sam", "Sam Brooks", "The updated layout is in the demo build now.", 27)
                        .copy(reactions = listOf(UiReaction("👍", 3, true))),
                    studioMessage("5", "mara", "Mara Vale", "Great. I’ll make one last pass before we share it with the team.", 29),
                    studioMessage("6", "alex", "Alex Lin", "I’m in the Listening Room if anyone wants to go through it together.", 31),
                ),
                editingId = null,
                onDoubleTapMessage = {},
                modifier = Modifier.weight(1f),
                reducedMotion = true,
            )
            MessageComposer(
                draft = "",
                onDraftChanged = {},
                placeholder = "Message #work-in-progress",
                editing = null,
                onCancelEdit = {},
                onSend = {},
            )
        }
    }
}

private fun studioMessage(id: String, user: String, name: String, message: String, minute: Int) =
    UiChatMessage(
        id = id,
        authorId = user,
        authorName = name,
        pronouns = null,
        text = message,
        timestampLabel = "12:$minute",
        timestampMs = 1_795_781_600_000L + minute * 60_000L,
        mine = user == "mara",
    )

@Composable
private fun PortfolioScreen(content: @Composable () -> Unit) {
    StonksTheme(darkTheme = true) {
        Surface(modifier = Modifier.fillMaxSize(), content = content)
    }
}

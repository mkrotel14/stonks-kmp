package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.StonksColors
import com.rdxlabs.stonks.android.home.model.UiVoiceParticipant
import com.rdxlabs.stonks.android.voice.VoiceSessionPhase
import com.rdxlabs.stonks.android.voice.VoiceSessionState

/**
 * Voice connection card rendered in the floating bottom stack while a call is
 * active — participants, status, and the full control set from the desktop
 * dock (camera, screen share, soundboard, mic, deafen, disconnect).
 */
@Composable
fun VoiceDock(
    state: VoiceSessionState,
    participants: List<UiVoiceParticipant>,
    onToggleCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onOpenSoundboard: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleDeafen: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ParticipantAvatars(participants)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = state.channelName ?: "Voice channel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (state.phase == VoiceSessionPhase.CONNECTED) {
                                StonksColors.Online
                            } else if (state.phase == VoiceSessionPhase.FAILED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                StonksColors.Away
                            },
                            CircleShape,
                        ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusLabel(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.phase == VoiceSessionPhase.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    DockButton(
                        icon = if (state.camera) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = if (state.camera) "Turn camera off" else "Turn camera on",
                        tint = if (state.camera) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        onClick = onToggleCamera,
                    )
                    DockButton(
                        icon = if (state.screenSharing) {
                            Icons.Default.StopScreenShare
                        } else {
                            Icons.Default.ScreenShare
                        },
                        contentDescription = if (state.screenSharing) "Stop sharing screen" else "Share screen",
                        tint = if (state.screenSharing) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        onClick = onToggleScreenShare,
                    )
                    DockButton(
                        icon = Icons.Default.MusicNote,
                        contentDescription = "Soundboard",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onOpenSoundboard,
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                }
                Row(horizontalArrangement = Arrangement.End) {
                    DockButton(
                        icon = if (state.muted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (state.muted) "Unmute microphone" else "Mute microphone",
                        tint = if (state.muted) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        onClick = onToggleMute,
                    )
                    DockButton(
                        icon = if (state.deafened) Icons.Default.HeadsetOff else Icons.Default.Headset,
                        contentDescription = if (state.deafened) "Undeafen" else "Deafen",
                        tint = if (state.deafened) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        onClick = onToggleDeafen,
                    )
                    DockButton(
                        icon = Icons.Default.CallEnd,
                        contentDescription = "Disconnect from voice channel",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = onDisconnect,
                    )
                }
            }
        }
    }
}

@Composable
private fun ParticipantAvatars(participants: List<UiVoiceParticipant>) {
    if (participants.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        participants.take(2).forEachIndexed { index, participant ->
            Box(
                modifier = if (index == 0) {
                    Modifier
                } else {
                    Modifier.offset(x = (-10).dp)
                },
            ) {
                Box(
                    modifier = Modifier.border(
                        2.dp,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        CircleShape,
                    ),
                ) {
                    StonksAvatar(participant.name, participant.avatarUrl, size = 26.dp)
                }
            }
        }
        if (participants.size > 2) {
            Text(
                text = "+${participants.size - 2}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun DockButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(icon, contentDescription = contentDescription, tint = tint)
    }
}

private fun statusLabel(state: VoiceSessionState): String = when (state.phase) {
    VoiceSessionPhase.CONNECTING -> "Connecting…"
    VoiceSessionPhase.CONNECTED -> "Voice connected"
    VoiceSessionPhase.RECONNECTING -> "Reconnecting…"
    VoiceSessionPhase.FAILED -> state.failure ?: "Voice connection failed"
    VoiceSessionPhase.IDLE -> ""
}

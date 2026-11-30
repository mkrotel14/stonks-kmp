package com.rdxlabs.stonks.android.home.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rdxlabs.stonks.android.design.StonksColors

@Composable
fun BotBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "BOT",
            color = StonksColors.OnAccent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Presence dot resolving the server-authored status the same way the desktop
 * does: connectivity comes from [online], while an Invisible/offline status
 * reads offline and Away/Busy/Focus get their own colors.
 */
@Composable
fun OnlineDot(online: Boolean, modifier: Modifier = Modifier, presence: String? = null) {
    val resolved = resolvePresence(online, presence)
    Box(
        modifier = modifier
            .size(12.dp)
            .background(
                when (resolved) {
                    PresenceState.ONLINE -> StonksColors.Online
                    PresenceState.AWAY -> StonksColors.Away
                    PresenceState.FOCUS -> MaterialTheme.colorScheme.primary
                    PresenceState.BUSY -> StonksColors.Danger
                    PresenceState.OFFLINE -> StonksColors.TextMuted
                },
                CircleShape,
            ),
    )
}

enum class PresenceState { ONLINE, AWAY, FOCUS, BUSY, OFFLINE }

/** Mirrors the desktop client's `resolvePresence` (src/ui/primitives/presence.ts). */
fun resolvePresence(online: Boolean, presence: String?): PresenceState {
    if (!online) return PresenceState.OFFLINE
    return when (presence?.lowercase()) {
        "idle", "away" -> PresenceState.AWAY
        "focus" -> PresenceState.FOCUS
        "busy" -> PresenceState.BUSY
        "invisible", "offline" -> PresenceState.OFFLINE
        else -> PresenceState.ONLINE
    }
}

@Composable
fun SheetHeader(title: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun SheetLeadingIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    Icon(
        icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdxlabs.stonks.android.design.components.SheetListItem

/** One selectable mention target in the composer autocomplete popup. */
data class MentionOption(
    val id: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null,
) {
    val label: String get() = "@$displayName"
    val subtitle: String get() = username
    val insertText: String get() = "@$displayName"
}

/** Replaces visible `@name` mentions with the protocol `<@id>` form before sending. */
fun resolveMentions(text: String, options: List<MentionOption>): String {
    var result = text
    options
        .sortedByDescending { it.displayName.length }
        .forEach { option ->
            val pattern = Regex("@" + Regex.escape(option.displayName) + """(?![\w-])""")
            result = pattern.replace(result, "<@${option.id}>")
        }
    return result
}

/**
 * Mention autocomplete shown above the composer while the draft ends with an
 * `@query` token. Offers `@everyone` / `@online` and matching members —
 * the desktop composer's mention popup, minus host-only commands.
 */
@Composable
fun MentionAutocompletePopup(
    query: String,
    members: List<MentionOption>,
    onSelect: (MentionOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalized = query.lowercase()
    val special = buildList {
        if ("everyone".startsWith(normalized)) {
            add(
                MentionOption(
                    id = "everyone",
                    displayName = "everyone",
                    username = "Notify everyone who can see this channel",
                ),
            )
        }
        if ("online".startsWith(normalized)) {
            add(
                MentionOption(
                    id = "online",
                    displayName = "online",
                    username = "Notify online members who can see this channel",
                ),
            )
        }
    }
    val matches = members
        .filter {
            normalized.isEmpty() ||
                it.label.lowercase().contains(normalized) ||
                it.subtitle.lowercase().contains(normalized)
        }
        .take(6)
    val options = special + matches
    if (options.isEmpty()) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
            items(options, key = { it.id }) { option ->
                SheetListItem(
                    title = option.label,
                    subtitle = option.subtitle.ifBlank { null },
                    onClick = { onSelect(option) },
                    leading = {
                        if (option.avatarUrl != null) {
                            StonksAvatar(option.label, option.avatarUrl, size = 28.dp)
                        } else {
                            Icon(
                                Icons.Default.AlternateEmail,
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

/** The trailing `@query` in a draft, when the cursor is completing a mention. */
fun trailingMentionQuery(draft: String): String? {
    val at = draft.lastIndexOf('@')
    if (at < 0) return null
    if (at > 0 && !draft[at - 1].isWhitespace()) return null
    val query = draft.substring(at + 1)
    return if (query.none { it.isWhitespace() }) query else null
}

/** Replaces the trailing `@query` with the chosen mention text. */
fun applyMention(draft: String, insertText: String): String {
    val at = draft.lastIndexOf('@')
    if (at < 0) return draft
    return draft.substring(0, at) + insertText + " "
}

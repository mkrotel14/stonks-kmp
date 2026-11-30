package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.rdxlabs.stonks.android.design.StonksColors
import com.rdxlabs.stonks.android.home.model.UiAttachment
import com.rdxlabs.stonks.android.home.model.UiEmbed

/** Attachments and rich embeds rendered below a message's text. */
@Composable
fun MessageContentExtras(
    attachments: List<UiAttachment>,
    embeds: List<UiEmbed>,
    modifier: Modifier = Modifier,
    onImageClick: (UiAttachment) -> Unit = {},
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attachments.forEach { attachment ->
            when {
                attachment.image -> AttachmentImage(attachment, onImageClick)
                attachment.video -> AttachmentVideo(attachment)
                attachment.audio -> AttachmentAudio(attachment)
                else -> AttachmentFile(attachment)
            }
        }
        embeds.forEach { embed -> EmbedCard(embed) }
    }
}

@Composable
private fun AttachmentImage(
    attachment: UiAttachment,
    onImageClick: (UiAttachment) -> Unit,
) {
    AsyncImage(
        model = attachment.url,
        contentDescription = attachment.filename,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = attachment.url.isNotEmpty()) {
                onImageClick(attachment)
            },
        contentScale = ContentScale.FillWidth,
    )
}

@Composable
private fun AttachmentVideo(attachment: UiAttachment) {
    val uriHandler = LocalUriHandler.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = attachment.url.isNotEmpty()) {
                uriHandler.openUri(attachment.url)
            },
        contentAlignment = Alignment.Center,
    ) {
        // Coil's VideoFrameDecoder renders a frame of the video as thumbnail.
        AsyncImage(
            model = attachment.url,
            contentDescription = attachment.filename,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 280.dp),
            contentScale = ContentScale.FillWidth,
        )
        PlayBadge()
    }
}

@Composable
private fun AttachmentFile(attachment: UiAttachment) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.clickable(enabled = attachment.url.isNotEmpty()) {
            uriHandler.openUri(attachment.url)
        },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = attachment.filename,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EmbedCard(embed: UiEmbed) {
    val uriHandler = LocalUriHandler.current
    val openUrl = embed.url
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
            Column(modifier = Modifier.padding(12.dp)) {
                embed.siteName?.let { site ->
                    Text(
                        text = site,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                embed.title?.let { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                embed.description?.let { description ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                    )
                }
                val playable = embed.videoUrl != null || embed.youTubeId != null
                val image = embed.imageUrl
                    ?: embed.youTubeId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                if (image != null) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = openUrl != null) {
                                openUrl?.let(uriHandler::openUri)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = image,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            contentScale = ContentScale.FillWidth,
                        )
                        if (playable) {
                            PlayBadge()
                        }
                    }
                }
                if (openUrl != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { uriHandler.openUri(openUrl) },
                    ) {
                        Text(
                            text = "Open link",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayBadge() {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.PlayArrow,
            contentDescription = "Play",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
    }
}

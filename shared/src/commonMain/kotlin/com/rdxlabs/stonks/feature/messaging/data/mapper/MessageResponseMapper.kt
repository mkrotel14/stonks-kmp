package com.rdxlabs.stonks.feature.messaging.data.mapper

import com.rdxlabs.stonks.feature.messaging.data.dto.MessageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedImageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedImageSizeDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedSpecialDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedVideoDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageFileDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageFileMetadataDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageInteractionsDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageMasqueradeDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageMemberReferenceDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessagePageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageSystemDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageUserReferenceDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageWebhookDto
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAttachment
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAuthor
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageEmbed
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageInteractions
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageReaction
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSystemEvent
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageWebhook

internal object MessageResponseMapper {
    fun page(dto: MessagePageDto, requestedLimit: Int): MessagePage {
        require(requestedLimit > 0) { "Requested message limit must be positive" }
        val usersById = dto.users.associateBy(MessageUserReferenceDto::id)
        val membersByUserId = dto.members.associateBy { it.id.user }
        return MessagePage(
            messages = dto.messages.map { message ->
                val authorId = message.authorContextId()
                message(
                    dto = message,
                    envelopeUser = authorId?.let(usersById::get),
                    envelopeMember = authorId?.let(membersByUserId::get),
                )
            },
            hasMore = dto.messages.size >= requestedLimit,
        )
    }

    fun message(dto: MessageDto): Message = message(dto, envelopeUser = null, envelopeMember = null)

    private fun message(
        dto: MessageDto,
        envelopeUser: MessageUserReferenceDto?,
        envelopeMember: MessageMemberReferenceDto?,
    ): Message {
        val inlineOrEnvelopeUser = dto.user ?: envelopeUser
        val inlineOrEnvelopeMember = dto.member ?: envelopeMember
        val author = when {
            dto.webhook != null -> dto.webhook.toAuthor(
                requireNotNull(dto.author) { "Webhook message ${dto.id} has no author identifier" },
            )

            dto.system != null -> {
                val authorId = requireNotNull(dto.authorContextId()) {
                    "System message ${dto.id} has no author context"
                }
                dto.system.toAuthor(authorId, inlineOrEnvelopeUser, inlineOrEnvelopeMember)
            }

            else -> {
                val authorId = requireNotNull(dto.author) { "Message ${dto.id} has no author identifier" }
                inlineOrEnvelopeUser?.takeIf { it.id == authorId }
                    ?.toAuthor(inlineOrEnvelopeMember?.takeIf { it.id.user == authorId })
                    ?: MessageAuthor(
                        id = authorId,
                        kind = MessageAuthor.Kind.USER,
                        username = "Unknown user",
                    )
            }
        }

        return Message(
            id = dto.id,
            nonce = dto.nonce,
            channelId = dto.channel,
            author = author,
            webhook = dto.webhook?.toDomain(),
            content = dto.content,
            system = dto.system?.toDomain(),
            attachments = dto.attachments.orEmpty().map(MessageFileDto::toDomain),
            editedAt = dto.edited,
            embeds = dto.embeds.orEmpty().map(MessageEmbedDto::toDomain),
            mentionedUserIds = dto.mentions.orEmpty(),
            mentionedRoleIds = dto.roleMentions.orEmpty(),
            replyIds = dto.replies.orEmpty(),
            reactions = dto.reactions.map { (emoji, userIds) -> MessageReaction(emoji, userIds.toSet()) },
            interactions = dto.interactions.toDomain(),
            masquerade = dto.masquerade?.toDomain(),
            pinned = dto.pinned == true,
            flags = MessageFlags(dto.flags),
        )
    }
}

private fun MessageDto.authorContextId(): String? = system?.actorId() ?: author

private fun MessageSystemDto.actorId(): String? = when (this) {
    is MessageSystemDto.Text -> null
    is MessageSystemDto.UserAdded -> by
    is MessageSystemDto.UserRemove -> by
    is MessageSystemDto.UserJoined -> id
    is MessageSystemDto.UserLeft -> id
    is MessageSystemDto.UserKicked -> id
    is MessageSystemDto.UserBanned -> id
    is MessageSystemDto.ChannelRenamed -> by
    is MessageSystemDto.ChannelDescriptionChanged -> by
    is MessageSystemDto.ChannelIconChanged -> by
    is MessageSystemDto.ChannelOwnershipChanged -> null
    is MessageSystemDto.MessagePinned -> by
    is MessageSystemDto.MessageUnpinned -> by
    is MessageSystemDto.CallStarted -> by
    is MessageSystemDto.Unknown -> attributes["by"] ?: attributes["id"]
}

private fun MessageWebhookDto.toAuthor(id: String): MessageAuthor = MessageAuthor(
    id = id,
    kind = MessageAuthor.Kind.WEBHOOK,
    username = name,
    avatarFileId = avatar,
    bot = true,
)

private fun MessageSystemDto.toAuthor(
    id: String,
    user: MessageUserReferenceDto?,
    member: MessageMemberReferenceDto?,
): MessageAuthor = MessageAuthor(
    id = id,
    kind = MessageAuthor.Kind.SYSTEM,
    username = user?.username ?: "System",
    displayName = user?.displayName,
    discriminator = user?.discriminator,
    avatarFileId = user?.avatar?.id,
    pronouns = user?.pronouns,
    memberNickname = member?.takeIf { it.id.user == id }?.nickname,
    memberAvatarFileId = member?.takeIf { it.id.user == id }?.avatar?.id,
    memberRoleIds = member?.takeIf { it.id.user == id }?.roles.orEmpty(),
    bot = user?.bot != null,
)

private fun MessageUserReferenceDto.toAuthor(member: MessageMemberReferenceDto?): MessageAuthor = MessageAuthor(
    id = id,
    kind = MessageAuthor.Kind.USER,
    username = username,
    displayName = displayName,
    discriminator = discriminator,
    avatarFileId = avatar?.id,
    pronouns = pronouns,
    memberNickname = member?.nickname,
    memberAvatarFileId = member?.avatar?.id,
    memberRoleIds = member?.roles.orEmpty(),
    bot = bot != null,
)

private fun MessageWebhookDto.toDomain(): MessageWebhook = MessageWebhook(name = name, avatarFileId = avatar)

internal fun MessageMasqueradeDto.toDomain(): MessageMasquerade = MessageMasquerade(
    name = name,
    avatarUrl = avatar,
    colour = colour,
)

internal fun MessageInteractionsDto.toDomain(): MessageInteractions = MessageInteractions(
    reactionOptions = reactions.orEmpty().toSet(),
    restrictReactions = restrictReactions,
)

private fun MessageFileDto.toDomain(): MessageAttachment = MessageAttachment(
    id = id,
    tag = tag,
    filename = filename,
    contentType = contentType,
    sizeBytes = size,
    metadata = metadata.toDomain(),
    deleted = deleted == true,
    reported = reported == true,
    messageId = messageId,
    userId = userId,
    serverId = serverId,
    objectId = objectId,
)

private fun MessageFileMetadataDto.toDomain(): MessageAttachment.Metadata = when (this) {
    MessageFileMetadataDto.File -> MessageAttachment.Metadata.File
    MessageFileMetadataDto.Text -> MessageAttachment.Metadata.Text
    is MessageFileMetadataDto.Image -> MessageAttachment.Metadata.Image(
        width = width,
        height = height,
        thumbHash = thumbhash?.map(Int::toByte)?.toByteArray(),
        animated = animated == true,
    )

    is MessageFileMetadataDto.Video -> MessageAttachment.Metadata.Video(width, height)
    MessageFileMetadataDto.Audio -> MessageAttachment.Metadata.Audio
    is MessageFileMetadataDto.Unknown -> MessageAttachment.Metadata.File
}

internal fun MessageEmbedDto.toDomain(): MessageEmbed = when (this) {
    is MessageEmbedDto.Website -> MessageEmbed.Website(
        url = url,
        originalUrl = originalUrl,
        special = special?.toDomain(),
        title = title,
        description = description,
        image = image?.toDomain(),
        video = video?.toDomain(),
        siteName = siteName,
        iconUrl = iconUrl,
        colour = colour,
    )

    is MessageEmbedDto.Image -> MessageEmbed.Image(url, width, height, size.toDomain())
    is MessageEmbedDto.Video -> MessageEmbed.Video(url, width, height)
    is MessageEmbedDto.Text -> MessageEmbed.Text(iconUrl, url, title, description, media?.toDomain(), colour)
    MessageEmbedDto.None -> MessageEmbed.None
    is MessageEmbedDto.Unknown -> MessageEmbed.None
}

private fun MessageEmbedImageDto.toDomain(): MessageEmbed.Image =
    MessageEmbed.Image(url, width, height, size.toDomain())

private fun MessageEmbedVideoDto.toDomain(): MessageEmbed.Video = MessageEmbed.Video(url, width, height)

private fun MessageEmbedImageSizeDto.toDomain(): MessageEmbed.Size = when (this) {
    MessageEmbedImageSizeDto.Large -> MessageEmbed.Size.LARGE
    MessageEmbedImageSizeDto.Preview -> MessageEmbed.Size.PREVIEW
}

private fun MessageEmbedSpecialDto.toDomain(): MessageEmbed.Special = when (this) {
    MessageEmbedSpecialDto.None -> MessageEmbed.Special.None
    MessageEmbedSpecialDto.Gif -> MessageEmbed.Special.Gif
    is MessageEmbedSpecialDto.YouTube -> MessageEmbed.Special.YouTube(id, creatorName, creatorUrl, timestamp)
    is MessageEmbedSpecialDto.Lightspeed -> MessageEmbed.Special.Lightspeed(contentType, id)
    is MessageEmbedSpecialDto.Twitch -> MessageEmbed.Special.Twitch(contentType, id)
    is MessageEmbedSpecialDto.Spotify -> MessageEmbed.Special.Spotify(contentType, id)
    MessageEmbedSpecialDto.Soundcloud -> MessageEmbed.Special.SoundCloud
    is MessageEmbedSpecialDto.Bandcamp -> MessageEmbed.Special.Bandcamp(contentType, id)
    is MessageEmbedSpecialDto.AppleMusic -> MessageEmbed.Special.AppleMusic(albumId, trackId)
    is MessageEmbedSpecialDto.Streamable -> MessageEmbed.Special.Streamable(id)
    is MessageEmbedSpecialDto.Unknown -> MessageEmbed.Special.Unknown(type, attributes)
}

private fun MessageSystemDto.toDomain(): MessageSystemEvent = when (this) {
    is MessageSystemDto.Text -> MessageSystemEvent.Text(content)
    is MessageSystemDto.UserAdded -> MessageSystemEvent.UserAdded(id, by)
    is MessageSystemDto.UserRemove -> MessageSystemEvent.UserRemoved(id, by)
    is MessageSystemDto.UserJoined -> MessageSystemEvent.UserJoined(id)
    is MessageSystemDto.UserLeft -> MessageSystemEvent.UserLeft(id)
    is MessageSystemDto.UserKicked -> MessageSystemEvent.UserKicked(id)
    is MessageSystemDto.UserBanned -> MessageSystemEvent.UserBanned(id)
    is MessageSystemDto.ChannelRenamed -> MessageSystemEvent.ChannelRenamed(name, by)
    is MessageSystemDto.ChannelDescriptionChanged -> MessageSystemEvent.ChannelDescriptionChanged(by)
    is MessageSystemDto.ChannelIconChanged -> MessageSystemEvent.ChannelIconChanged(by)
    is MessageSystemDto.ChannelOwnershipChanged -> MessageSystemEvent.ChannelOwnershipChanged(from, to)
    is MessageSystemDto.MessagePinned -> MessageSystemEvent.MessagePinned(id, by)
    is MessageSystemDto.MessageUnpinned -> MessageSystemEvent.MessageUnpinned(id, by)
    is MessageSystemDto.CallStarted -> MessageSystemEvent.CallStarted(by, finishedAt)
    is MessageSystemDto.Unknown -> MessageSystemEvent.Unknown(type, attributes)
}

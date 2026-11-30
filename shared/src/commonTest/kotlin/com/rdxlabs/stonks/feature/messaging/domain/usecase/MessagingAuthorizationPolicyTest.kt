package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.SendableEmbed
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessagingAuthorizationPolicyTest {
    private val f = MessagingUseCaseFixtures
    private val policy = MessagingAuthorizationPolicy()

    @Test
    fun readRequiresBothViewChannelAndHistoryAndMissingContextIsNotFound() {
        assertNull(
            policy.requireRead(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.READ_MESSAGE_HISTORY),
                f.CHANNEL_ID
            )
        )
        assertCode(AppErrorCode.UNAUTHORIZED, policy.requireRead(f.snapshot(Permission.VIEW_CHANNEL), f.CHANNEL_ID))
        assertCode(
            AppErrorCode.UNAUTHORIZED,
            policy.requireRead(f.snapshot(Permission.READ_MESSAGE_HISTORY), f.CHANNEL_ID)
        )
        assertCode(AppErrorCode.NOT_FOUND, policy.requireRead(f.snapshot(), "missing"))
    }

    @Test
    fun sendAddsPermissionsForEveryOptionalCapabilityAndMentionSyntax() {
        assertNull(policy.requireSend(f.snapshot(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE), f.send))
        val request = f.send.copy(
            content = "@everyone @online <%role>",
            attachmentIds = listOf("file"),
            embeds = listOf(SendableEmbed(title = "embed")),
            masquerade = MessageMasquerade(name = "alias"),
        )
        val all = f.snapshot(
            Permission.VIEW_CHANNEL,
            Permission.SEND_MESSAGE,
            Permission.UPLOAD_FILES,
            Permission.SEND_EMBEDS,
            Permission.MASQUERADE,
            Permission.MENTION_EVERYONE,
            Permission.MENTION_ROLES,
        )
        assertNull(policy.requireSend(all, request))
        listOf(
            Permission.UPLOAD_FILES,
            Permission.SEND_EMBEDS,
            Permission.MASQUERADE,
            Permission.MENTION_EVERYONE,
            Permission.MENTION_ROLES,
        ).forEach { omitted ->
            val allowed = listOf(
                Permission.VIEW_CHANNEL,
                Permission.SEND_MESSAGE,
                Permission.UPLOAD_FILES,
                Permission.SEND_EMBEDS,
                Permission.MASQUERADE,
                Permission.MENTION_EVERYONE,
                Permission.MENTION_ROLES,
            ).filterNot { it == omitted }.toTypedArray()
            assertCode(AppErrorCode.UNAUTHORIZED, policy.requireSend(f.snapshot(*allowed), request))
        }
    }

    @Test
    fun editRequiresSendAndRejectsMismatchedOrForeignKnownMessage() {
        val allowed = f.snapshot(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE)
        assertNull(policy.requireEdit(allowed, f.CHANNEL_ID, f.MESSAGE_ID, f.message))
        assertNull(policy.requireEdit(allowed, f.CHANNEL_ID, f.MESSAGE_ID, null))
        assertCode(AppErrorCode.UNAUTHORIZED, policy.requireEdit(allowed, f.CHANNEL_ID, "other", f.message))
        assertCode(
            AppErrorCode.UNAUTHORIZED,
            policy.requireEdit(allowed, f.CHANNEL_ID, f.MESSAGE_ID, f.message.copy(channelId = "other")),
        )
        assertCode(
            AppErrorCode.UNAUTHORIZED,
            policy.requireEdit(allowed, f.CHANNEL_ID, f.MESSAGE_ID, f.message.copy(author = f.otherAuthor)),
        )
    }

    @Test
    fun deleteRoutesOwnMessagesToSendAndForeignOrUnknownMessagesToManage() {
        assertNull(
            policy.requireDelete(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE),
                f.CHANNEL_ID,
                f.MESSAGE_ID,
                f.message
            )
        )
        assertCode(
            AppErrorCode.UNAUTHORIZED,
            policy.requireDelete(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.MANAGE_MESSAGES),
                f.CHANNEL_ID,
                f.MESSAGE_ID,
                f.message
            ),
        )
        val foreign = f.message.copy(author = f.otherAuthor)
        assertNull(
            policy.requireDelete(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.MANAGE_MESSAGES),
                f.CHANNEL_ID,
                f.MESSAGE_ID,
                foreign
            )
        )
        assertNull(
            policy.requireDelete(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.MANAGE_MESSAGES),
                f.CHANNEL_ID,
                f.MESSAGE_ID,
                null
            )
        )
        assertCode(
            AppErrorCode.NOT_FOUND,
            policy.requireDelete(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.MANAGE_MESSAGES),
                f.CHANNEL_ID,
                "other",
                f.message
            ),
        )
    }

    @Test
    fun bulkPinAcknowledgeReactionAndUploadUseTheirSpecificPermissions() {
        assertNull(
            policy.requireBulkDelete(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.MANAGE_MESSAGES),
                f.CHANNEL_ID
            )
        )
        assertNull(policy.requirePin(f.snapshot(Permission.VIEW_CHANNEL, Permission.MANAGE_MESSAGES), f.CHANNEL_ID))
        assertNull(policy.requirePin(f.snapshot(channel = f.channel(serverId = null)), f.CHANNEL_ID))
        assertNull(policy.requireAcknowledge(f.snapshot(Permission.VIEW_CHANNEL), f.CHANNEL_ID))
        assertNull(policy.requireReaction(f.snapshot(Permission.VIEW_CHANNEL, Permission.REACT), f.CHANNEL_ID))
        assertNull(policy.requireUpload(f.snapshot(Permission.VIEW_CHANNEL, Permission.UPLOAD_FILES), f.CHANNEL_ID))

        assertCode(AppErrorCode.UNAUTHORIZED, policy.requireBulkDelete(f.snapshot(), f.CHANNEL_ID))
        assertCode(AppErrorCode.UNAUTHORIZED, policy.requirePin(f.snapshot(), f.CHANNEL_ID))
        assertCode(AppErrorCode.UNAUTHORIZED, policy.requireAcknowledge(f.snapshot(), f.CHANNEL_ID))
        assertCode(AppErrorCode.UNAUTHORIZED, policy.requireReaction(f.snapshot(), f.CHANNEL_ID))
        assertCode(AppErrorCode.UNAUTHORIZED, policy.requireUpload(f.snapshot(), f.CHANNEL_ID))
    }

    @Test
    fun reactionRemovalRoutesCurrentUserDifferentlyFromModerationOperations() {
        assertNull(
            policy.requireReactionRemoval(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.REACT),
                f.CHANNEL_ID,
                ReactionRemoval.CurrentUser
            )
        )
        val moderator = f.snapshot(Permission.VIEW_CHANNEL, Permission.REACT, Permission.MANAGE_MESSAGES)
        assertNull(policy.requireReactionRemoval(moderator, f.CHANNEL_ID, ReactionRemoval.User("user")))
        assertNull(policy.requireReactionRemoval(moderator, f.CHANNEL_ID, ReactionRemoval.AllUsers))
        assertNull(policy.requireClearReactions(moderator, f.CHANNEL_ID))

        assertCode(
            AppErrorCode.UNAUTHORIZED,
            policy.requireReactionRemoval(
                f.snapshot(Permission.VIEW_CHANNEL, Permission.REACT),
                f.CHANNEL_ID,
                ReactionRemoval.AllUsers,
            ),
        )
        assertCode(
            AppErrorCode.UNAUTHORIZED,
            policy.requireClearReactions(f.snapshot(Permission.VIEW_CHANNEL, Permission.REACT), f.CHANNEL_ID)
        )
    }

    private fun assertCode(expected: AppErrorCode, error: com.rdxlabs.stonks.core.error.AppError?) {
        assertEquals(expected, error?.code)
    }
}

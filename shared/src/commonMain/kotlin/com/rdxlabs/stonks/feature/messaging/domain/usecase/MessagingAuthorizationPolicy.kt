package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine

public class MessagingAuthorizationPolicy(
    private val permissionEngine: PermissionEngine = PermissionEngine(),
) {
    public fun requireRead(snapshot: GatewaySnapshot, channelId: String): AppError? =
        requireChannelPermissions(
            snapshot,
            channelId,
            Permission.VIEW_CHANNEL,
            Permission.READ_MESSAGE_HISTORY,
        )

    public fun requireSend(snapshot: GatewaySnapshot, request: SendMessageRequest): AppError? {
        val required = mutableSetOf(Permission.SEND_MESSAGE)
        if (request.attachmentIds.isNotEmpty()) required += Permission.UPLOAD_FILES
        if (request.embeds.isNotEmpty()) required += Permission.SEND_EMBEDS
        if (request.masquerade != null) required += Permission.MASQUERADE
        if (request.content.mentionsEveryone()) required += Permission.MENTION_EVERYONE
        if (request.content.mentionsRole()) required += Permission.MENTION_ROLES
        return requireChannelPermissions(snapshot, request.channelId, *required.toTypedArray())
    }

    public fun requireEdit(
        snapshot: GatewaySnapshot,
        channelId: String,
        messageId: String,
        message: Message?,
    ): AppError? {
        requireChannelPermissions(snapshot, channelId, Permission.SEND_MESSAGE)?.let { return it }
        if (message != null &&
            (message.id != messageId || message.channelId != channelId || message.author.id != snapshot.currentUser.id)
        ) {
            return unauthorized()
        }
        return null
    }

    public fun requireDelete(
        snapshot: GatewaySnapshot,
        channelId: String,
        messageId: String,
        message: Message?,
    ): AppError? {
        if (message != null && (message.id != messageId || message.channelId != channelId)) return unavailable()
        val permission = if (message?.author?.id == snapshot.currentUser.id) {
            Permission.SEND_MESSAGE
        } else {
            Permission.MANAGE_MESSAGES
        }
        return requireChannelPermissions(snapshot, channelId, permission)
    }

    public fun requireBulkDelete(snapshot: GatewaySnapshot, channelId: String): AppError? =
        requireChannelPermissions(snapshot, channelId, Permission.MANAGE_MESSAGES)

    public fun requirePin(snapshot: GatewaySnapshot, channelId: String): AppError? {
        val channel = snapshot.channels[channelId] ?: return unavailable()
        return if (channel.serverId == null) null else {
            requireChannelPermissions(snapshot, channelId, Permission.MANAGE_MESSAGES)
        }
    }

    public fun requireAcknowledge(snapshot: GatewaySnapshot, channelId: String): AppError? =
        requireChannelPermissions(snapshot, channelId, Permission.VIEW_CHANNEL)

    public fun requireReaction(snapshot: GatewaySnapshot, channelId: String): AppError? =
        requireChannelPermissions(snapshot, channelId, Permission.REACT)

    public fun requireReactionRemoval(
        snapshot: GatewaySnapshot,
        channelId: String,
        removal: ReactionRemoval,
    ): AppError? = when (removal) {
        ReactionRemoval.CurrentUser -> requireReaction(snapshot, channelId)
        is ReactionRemoval.User,
        ReactionRemoval.AllUsers -> requireChannelPermissions(
            snapshot,
            channelId,
            Permission.REACT,
            Permission.MANAGE_MESSAGES,
        )
    }

    public fun requireClearReactions(snapshot: GatewaySnapshot, channelId: String): AppError? =
        requireChannelPermissions(snapshot, channelId, Permission.REACT, Permission.MANAGE_MESSAGES)

    public fun requireUpload(snapshot: GatewaySnapshot, channelId: String): AppError? =
        requireChannelPermissions(snapshot, channelId, Permission.UPLOAD_FILES)

    private fun requireChannelPermissions(
        snapshot: GatewaySnapshot,
        channelId: String,
        vararg required: Permission,
    ): AppError? = when (val evaluation = permissionEngine.evaluateChannel(snapshot, channelId)) {
        is PermissionEvaluation.Available -> if (evaluation.permissions.allowsAll(*required)) null else unauthorized()
        is PermissionEvaluation.Unavailable -> unavailable()
    }

    private fun String?.mentionsEveryone(): Boolean =
        this?.let { content -> "@everyone" in content || "@online" in content } == true

    private fun String?.mentionsRole(): Boolean = this?.contains("<%") == true

    private fun unauthorized(): AppError = AppError(
        code = AppErrorCode.UNAUTHORIZED,
        message = "You are not authorized to perform this messaging action.",
        retryable = false,
    )

    private fun unavailable(): AppError = AppError(
        code = AppErrorCode.NOT_FOUND,
        message = "The requested messaging resource is unavailable.",
        retryable = false,
    )
}

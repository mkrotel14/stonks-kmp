package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface TimelineAction {
    public data class Activate(val owner: TimelineOwner) : TimelineAction
    public data class InitialLoaded(val owner: TimelineOwner, val page: MessagePage) : TimelineAction
    public data class BeginOlderLoad(val owner: TimelineOwner, val beforeMessageId: String) : TimelineAction
    public data class OlderLoaded(val owner: TimelineOwner, val page: MessagePage) : TimelineAction
    public data class LoadFailed(val owner: TimelineOwner, val message: String) : TimelineAction
    public data class GatewayMutation(val mutation: MessagingGatewayMutation) : TimelineAction
    public data class OptimisticSend(val token: OptimisticMutationToken, val message: Message) : TimelineAction
    public data class OptimisticEdit(
        val token: OptimisticMutationToken,
        val messageId: String,
        val content: String,
        val editedAt: String,
    ) : TimelineAction

    public data class OptimisticDelete(val token: OptimisticMutationToken, val messageId: String) : TimelineAction
    public data class OptimisticPin(val token: OptimisticMutationToken, val messageId: String, val pinned: Boolean) :
        TimelineAction

    public data class OptimisticReaction(
        val token: OptimisticMutationToken,
        val messageId: String,
        val emoji: String,
        val userId: String,
        val reacted: Boolean,
    ) : TimelineAction

    public data class CommitOptimistic(val token: OptimisticMutationToken, val authoritativeMessage: Message? = null) :
        TimelineAction

    public data class RollbackOptimistic(val token: OptimisticMutationToken) : TimelineAction
    public data object Clear : TimelineAction
}

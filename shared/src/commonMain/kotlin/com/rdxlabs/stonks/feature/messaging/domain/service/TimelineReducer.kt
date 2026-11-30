package com.rdxlabs.stonks.feature.messaging.domain.service

import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePatch
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageReaction
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageValueChange
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import com.rdxlabs.stonks.feature.messaging.domain.model.OptimisticMutationToken
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineAction
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineOwner
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelinePhase
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineRollback
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineState

public object TimelineReducer {
    public fun reduce(state: TimelineState, action: TimelineAction): TimelineState = when (action) {
        is TimelineAction.Activate -> activate(state, action.owner)
        is TimelineAction.InitialLoaded -> initialLoaded(state, action)
        is TimelineAction.BeginOlderLoad -> beginOlder(state, action)
        is TimelineAction.OlderLoaded -> olderLoaded(state, action)
        is TimelineAction.LoadFailed -> loadFailed(state, action)
        is TimelineAction.GatewayMutation -> gateway(state, action.mutation)
        is TimelineAction.OptimisticSend -> optimisticSend(state, action)
        is TimelineAction.OptimisticEdit -> optimisticChange(
            state,
            action.token,
            OptimisticMutationToken.Kind.EDIT,
            action.messageId,
        ) { it.copy(content = action.content, editedAt = action.editedAt) }

        is TimelineAction.OptimisticDelete -> optimisticDelete(state, action)
        is TimelineAction.OptimisticPin -> optimisticChange(
            state,
            action.token,
            OptimisticMutationToken.Kind.PIN,
            action.messageId,
        ) { it.copy(pinned = action.pinned) }

        is TimelineAction.OptimisticReaction -> optimisticChange(
            state,
            action.token,
            OptimisticMutationToken.Kind.REACTION,
            action.messageId,
        ) { it.copy(reactions = reactionMembership(it.reactions, action.emoji, action.userId, action.reacted)) }

        is TimelineAction.CommitOptimistic -> commit(state, action)
        is TimelineAction.RollbackOptimistic -> rollback(state, action.token)
        TimelineAction.Clear -> TimelineState(maximumMessageCount = state.maximumMessageCount)
    }

    private fun activate(state: TimelineState, owner: TimelineOwner): TimelineState {
        if (state.channelId != null && owner.generation <= state.generation) return state
        return TimelineState(
            channelId = owner.channelId,
            generation = owner.generation,
            phase = TimelinePhase.LoadingInitial(owner),
            maximumMessageCount = state.maximumMessageCount,
        )
    }

    private fun initialLoaded(state: TimelineState, action: TimelineAction.InitialLoaded): TimelineState {
        if (!state.owns(action.owner) || state.phase !is TimelinePhase.LoadingInitial) return state
        val replayed = state.fetchMutationReplay.fold(action.page.messages) { messages, mutation ->
            applyGateway(messages, mutation)
        }
        val merged = deduplicateAscending(replayed + state.messages)
        val bounded = merged.takeLast(state.maximumMessageCount)
        return state.copy(
            phase = TimelinePhase.Ready,
            messages = bounded,
            hasMore = action.page.hasMore,
            hasGap = state.hasGap || bounded.size < merged.size,
            fetchMutationReplay = emptyList(),
        )
    }

    private fun beginOlder(state: TimelineState, action: TimelineAction.BeginOlderLoad): TimelineState {
        if (!state.owns(action.owner) || state.phase !is TimelinePhase.Ready || !state.hasMore) return state
        if (state.messages.firstOrNull()?.id != action.beforeMessageId) return state
        return state.copy(
            phase = TimelinePhase.LoadingOlder(action.owner, action.beforeMessageId),
            fetchMutationReplay = emptyList(),
        )
    }

    private fun olderLoaded(state: TimelineState, action: TimelineAction.OlderLoaded): TimelineState {
        val phase = state.phase as? TimelinePhase.LoadingOlder ?: return state
        if (!state.owns(action.owner) || phase.owner != action.owner) return state
        val replayed = state.fetchMutationReplay.fold(action.page.messages) { messages, mutation ->
            applyGateway(messages, mutation)
        }
        val merged = deduplicateAscending(replayed + state.messages)
        val bounded = if (merged.size <= state.maximumMessageCount) merged else merged.take(state.maximumMessageCount)
        return state.copy(
            phase = TimelinePhase.Ready,
            messages = bounded,
            hasMore = action.page.hasMore,
            hasGap = state.hasGap || bounded.size < merged.size,
            fetchMutationReplay = emptyList(),
        )
    }

    private fun loadFailed(state: TimelineState, action: TimelineAction.LoadFailed): TimelineState {
        if (!state.owns(action.owner) || state.phase !is TimelinePhase.LoadingInitial && state.phase !is TimelinePhase.LoadingOlder) {
            return state
        }
        return state.copy(phase = TimelinePhase.Failed(action.message), fetchMutationReplay = emptyList())
    }

    private fun gateway(state: TimelineState, mutation: MessagingGatewayMutation): TimelineState {
        if (state.channelId != mutation.channelId) return state
        var messages = state.messages
        var rollbacks = state.rollbacks

        if (mutation is MessagingGatewayMutation.Created && mutation.message.nonce != null) {
            val matched = rollbacks.values.firstOrNull { rollback ->
                rollback.token.kind == OptimisticMutationToken.Kind.SEND &&
                        messages.firstOrNull { it.id == rollback.messageId }?.nonce == mutation.message.nonce
            }
            if (matched != null) {
                messages = messages.filterNot { it.id == matched.messageId }
                rollbacks = rollbacks - matched.token.value
            }
        }

        messages = applyGateway(messages, mutation)
        rollbacks = patchRollbacks(rollbacks, mutation)
        val bounded = messages.takeLast(state.maximumMessageCount)
        val replay = if (state.phase is TimelinePhase.LoadingInitial || state.phase is TimelinePhase.LoadingOlder) {
            state.fetchMutationReplay + mutation
        } else {
            state.fetchMutationReplay
        }
        return state.copy(
            messages = bounded,
            hasGap = state.hasGap || bounded.size < messages.size,
            fetchMutationReplay = replay,
            rollbacks = rollbacks,
        )
    }

    private fun optimisticSend(state: TimelineState, action: TimelineAction.OptimisticSend): TimelineState {
        if (!state.accepts(
                action.token,
                OptimisticMutationToken.Kind.SEND
            ) || action.message.channelId != state.channelId
        ) return state
        val rollback = TimelineRollback(
            action.token,
            action.message.id,
            previousMessage = null,
            previousIndex = state.messages.size
        )
        val merged = deduplicateAscending(state.messages + action.message)
        val bounded = merged.takeLast(state.maximumMessageCount)
        return state.copy(
            messages = bounded,
            hasGap = state.hasGap || bounded.size < merged.size,
            rollbacks = state.rollbacks + (action.token.value to rollback),
        )
    }

    private fun optimisticChange(
        state: TimelineState,
        token: OptimisticMutationToken,
        expectedKind: OptimisticMutationToken.Kind,
        messageId: String,
        update: (Message) -> Message,
    ): TimelineState {
        if (!state.accepts(token, expectedKind)) return state
        val index = state.messages.indexOfFirst { it.id == messageId }
        if (index < 0) return state
        val previous = state.messages[index]
        val rollback = TimelineRollback(token, messageId, previous, index)
        return state.copy(
            messages = state.messages.map { if (it.id == messageId) update(it) else it },
            rollbacks = state.rollbacks + (token.value to rollback),
        )
    }

    private fun optimisticDelete(state: TimelineState, action: TimelineAction.OptimisticDelete): TimelineState {
        if (!state.accepts(action.token, OptimisticMutationToken.Kind.DELETE)) return state
        val index = state.messages.indexOfFirst { it.id == action.messageId }
        if (index < 0) return state
        val rollback = TimelineRollback(action.token, action.messageId, state.messages[index], index)
        return state.copy(
            messages = state.messages.filterNot { it.id == action.messageId },
            rollbacks = state.rollbacks + (action.token.value to rollback),
        )
    }

    private fun commit(state: TimelineState, action: TimelineAction.CommitOptimistic): TimelineState {
        val rollback = state.rollbacks[action.token.value] ?: return state
        if (rollback.token != action.token || !state.owns(action.token.owner)) return state
        var messages = state.messages
        action.authoritativeMessage?.let { authoritative ->
            messages = messages.filterNot { it.id == rollback.messageId || it.id == authoritative.id } + authoritative
            messages = deduplicateAscending(messages)
        }
        return state.copy(messages = messages, rollbacks = state.rollbacks - action.token.value)
    }

    private fun rollback(state: TimelineState, token: OptimisticMutationToken): TimelineState {
        val rollback = state.rollbacks[token.value] ?: return state
        if (rollback.token != token || !state.owns(token.owner)) return state
        val withoutCurrent = state.messages.filterNot { it.id == rollback.messageId }
        val restored = rollback.previousMessage?.let { deduplicateAscending(withoutCurrent + it) } ?: withoutCurrent
        return state.copy(messages = restored, rollbacks = state.rollbacks - token.value)
    }

    private fun patchRollbacks(
        rollbacks: Map<String, TimelineRollback>,
        mutation: MessagingGatewayMutation,
    ): Map<String, TimelineRollback> {
        val messageId = mutation.messageIdOrNull() ?: return rollbacks
        if (mutation is MessagingGatewayMutation.Deleted) return rollbacks.filterValues { it.messageId != messageId }
        return rollbacks.mapValues { (_, rollback) ->
            if (rollback.messageId != messageId || rollback.previousMessage == null) rollback
            else rollback.copy(previousMessage = applyGateway(listOf(rollback.previousMessage), mutation).firstOrNull())
        }
    }

    private fun applyGateway(messages: List<Message>, mutation: MessagingGatewayMutation): List<Message> =
        when (mutation) {
            is MessagingGatewayMutation.Created -> deduplicateAscending(messages + mutation.message)
            is MessagingGatewayMutation.Deleted -> messages.filterNot { it.id == mutation.messageId }
            is MessagingGatewayMutation.Updated -> messages.map {
                if (it.id == mutation.messageId) applyPatch(it, mutation.patch) else it
            }

            is MessagingGatewayMutation.EmbedsAppended -> messages.map {
                if (it.id == mutation.messageId) it.copy(embeds = it.embeds + mutation.embeds) else it
            }

            is MessagingGatewayMutation.ReactionAdded -> messages.map {
                if (it.id == mutation.messageId) it.copy(
                    reactions = reactionMembership(it.reactions, mutation.emoji, mutation.userId, included = true),
                ) else it
            }

            is MessagingGatewayMutation.ReactionRemoved -> messages.map {
                if (it.id == mutation.messageId) it.copy(
                    reactions = reactionMembership(it.reactions, mutation.emoji, mutation.userId, included = false),
                ) else it
            }

            is MessagingGatewayMutation.ReactionRemovedAll -> messages.map {
                if (it.id == mutation.messageId) {
                    it.copy(reactions = it.reactions.filterNot { reaction -> reaction.emoji == mutation.emoji })
                } else {
                    it
                }
            }

            is MessagingGatewayMutation.ReactionsCleared -> messages.map {
                if (it.id == mutation.messageId) it.copy(reactions = emptyList()) else it
            }
        }

    private fun applyPatch(message: Message, patch: MessagePatch): Message = message.copy(
        content = patch.content.resolve(message.content),
        editedAt = patch.editedAt.resolve(message.editedAt),
        pinned = patch.pinned.resolve(message.pinned) ?: false,
        reactions = patch.reactions.resolve(message.reactions).orEmpty(),
        embeds = patch.embeds.resolve(message.embeds).orEmpty(),
        masquerade = patch.masquerade.resolve(message.masquerade),
        flags = patch.flags.resolve(message.flags) ?: message.flags,
    )

    private fun reactionMembership(
        reactions: List<MessageReaction>,
        emoji: String,
        userId: String,
        included: Boolean,
    ): List<MessageReaction> {
        val existing = reactions.firstOrNull { it.emoji == emoji }
        val users = if (included) existing?.userIds.orEmpty() + userId else existing?.userIds.orEmpty() - userId
        val result = reactions.filterNot { it.emoji == emoji }.toMutableList()
        if (users.isNotEmpty()) result += MessageReaction(emoji, users)
        return result.sortedBy(MessageReaction::emoji)
    }

    private fun deduplicateAscending(messages: List<Message>): List<Message> =
        messages.associateBy(Message::id).values.sortedBy(Message::id)

    private fun TimelineState.owns(owner: TimelineOwner): Boolean =
        channelId == owner.channelId && generation == owner.generation

    private fun TimelineState.accepts(
        token: OptimisticMutationToken,
        expectedKind: OptimisticMutationToken.Kind
    ): Boolean =
        token.kind == expectedKind && owns(token.owner) && token.value.isNotEmpty() && token.value !in rollbacks

    private fun MessagingGatewayMutation.messageIdOrNull(): String? = when (this) {
        is MessagingGatewayMutation.Created -> message.id
        is MessagingGatewayMutation.Updated -> messageId
        is MessagingGatewayMutation.EmbedsAppended -> messageId
        is MessagingGatewayMutation.Deleted -> messageId
        is MessagingGatewayMutation.ReactionAdded -> messageId
        is MessagingGatewayMutation.ReactionRemoved -> messageId
        is MessagingGatewayMutation.ReactionRemovedAll -> messageId
        is MessagingGatewayMutation.ReactionsCleared -> messageId
    }

    private fun <T> MessageValueChange<T>.resolve(previous: T?): T? = when (this) {
        MessageValueChange.Unchanged -> previous
        MessageValueChange.Clear -> null
        is MessageValueChange.Set -> value
    }
}

package com.rdxlabs.stonks.feature.messaging.domain.service

import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAuthor
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageEmbed
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePatch
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageReaction
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageValueChange
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import com.rdxlabs.stonks.feature.messaging.domain.model.OptimisticMutationToken
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineAction
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineOwner
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelinePhase
import com.rdxlabs.stonks.feature.messaging.domain.model.TimelineState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TimelineReducerTest {
    private val owner = TimelineOwner("channel", 2)

    @Test
    fun activationResetsForNewGenerationAndIgnoresStaleOrSameGeneration() {
        val existing = ready(messages = listOf(message("02")), generation = 2)
        assertSame(existing, reduce(existing, TimelineAction.Activate(TimelineOwner("other", 1))))
        assertSame(existing, reduce(existing, TimelineAction.Activate(TimelineOwner("other", 2))))

        val activated = reduce(existing, TimelineAction.Activate(TimelineOwner("other", 3)))
        assertEquals("other", activated.channelId)
        assertEquals(3, activated.generation)
        assertTrue(activated.messages.isEmpty())
        assertEquals(7, activated.maximumMessageCount)
        assertIs<TimelinePhase.LoadingInitial>(activated.phase)
    }

    @Test
    fun initialLoadRejectsWrongOwnerMergesSortsDeduplicatesAndKeepsNewestBound() {
        val loading = TimelineState(
            channelId = owner.channelId,
            generation = owner.generation,
            phase = TimelinePhase.LoadingInitial(owner),
            messages = listOf(message("03", "live-three"), message("05")),
            maximumMessageCount = 3,
        )
        val wrong = TimelineAction.InitialLoaded(TimelineOwner("channel", 1), MessagePage(listOf(message("01")), true))
        assertSame(loading, reduce(loading, wrong))

        val result = reduce(
            loading,
            TimelineAction.InitialLoaded(
                owner,
                MessagePage(listOf(message("01"), message("03", "page-three"), message("04")), true)
            ),
        )
        assertEquals(listOf("03", "04", "05"), result.messages.map(Message::id))
        assertEquals("live-three", result.messages.first().content)
        assertTrue(result.hasMore)
        assertTrue(result.hasGap)
        assertIs<TimelinePhase.Ready>(result.phase)
    }

    @Test
    fun gatewayMutationsDuringInitialFetchReplayOverFetchedPage() {
        var state = TimelineState("channel", 2, TimelinePhase.LoadingInitial(owner), maximumMessageCount = 10)
        state = gateway(state, MessagingGatewayMutation.Created(message("03", "live")))
        state = gateway(
            state,
            MessagingGatewayMutation.Updated("channel", "02", MessagePatch(content = MessageValueChange.Set("updated")))
        )
        state = gateway(state, MessagingGatewayMutation.Deleted("channel", "01"))
        assertEquals(3, state.fetchMutationReplay.size)

        val loaded = reduce(
            state,
            TimelineAction.InitialLoaded(
                owner,
                MessagePage(listOf(message("01"), message("02", "old"), message("03", "stale")), false)
            ),
        )
        assertEquals(listOf("02", "03"), loaded.messages.map(Message::id))
        assertEquals(listOf("updated", "live"), loaded.messages.map(Message::content))
        assertTrue(loaded.fetchMutationReplay.isEmpty())
    }

    @Test
    fun olderLoadRequiresReadyMoreAndExactOldestThenKeepsOldestBound() {
        val base = ready(listOf(message("04"), message("05")), maximum = 3, hasMore = true)
        assertSame(base, reduce(base, TimelineAction.BeginOlderLoad(owner, "05")))
        val loading = reduce(base, TimelineAction.BeginOlderLoad(owner, "04"))
        assertIs<TimelinePhase.LoadingOlder>(loading.phase)

        val result = reduce(
            loading,
            TimelineAction.OlderLoaded(
                owner,
                MessagePage(listOf(message("01"), message("02"), message("04", "duplicate")), false)
            ),
        )
        assertEquals(listOf("01", "02", "04"), result.messages.map(Message::id))
        assertEquals("old", result.messages.last().content)
        assertFalse(result.hasMore)
        assertTrue(result.hasGap)
    }

    @Test
    fun loadFailureOnlyAppliesToOwnedActiveLoadAndClearPreservesBound() {
        val loading = TimelineState("channel", 2, TimelinePhase.LoadingInitial(owner), maximumMessageCount = 4)
        assertSame(loading, reduce(loading, TimelineAction.LoadFailed(TimelineOwner("other", 2), "wrong")))
        val failed = reduce(loading, TimelineAction.LoadFailed(owner, "network"))
        assertEquals(TimelinePhase.Failed("network"), failed.phase)
        assertEquals(TimelineState(maximumMessageCount = 4), reduce(failed, TimelineAction.Clear))
    }

    @Test
    fun gatewayCreateDeduplicatesSortsBoundsAndWrongChannelIsIdentity() {
        val base = ready(listOf(message("02"), message("03")), maximum = 2)
        assertSame(base, gateway(base, MessagingGatewayMutation.Created(message("04", channel = "other"))))
        val duplicate = gateway(base, MessagingGatewayMutation.Created(message("02", "replacement")))
        assertEquals(listOf("02", "03"), duplicate.messages.map(Message::id))
        assertEquals("replacement", duplicate.messages.first().content)

        val bounded = gateway(duplicate, MessagingGatewayMutation.Created(message("04")))
        assertEquals(listOf("03", "04"), bounded.messages.map(Message::id))
        assertTrue(bounded.hasGap)
    }

    @Test
    fun authoritativeDeleteEmbedAppendAndDuplicateGatewayEventsAreIdempotentWhereRequired() {
        val embed = MessageEmbed.Text(title = "preview")
        var state = ready(listOf(message("01"), message("02")))
        state = gateway(state, MessagingGatewayMutation.Deleted("channel", "01"))
        state = gateway(state, MessagingGatewayMutation.Deleted("channel", "01"))
        assertEquals(listOf("02"), state.messages.map(Message::id))

        state = gateway(state, MessagingGatewayMutation.EmbedsAppended("channel", "02", listOf(embed)))
        assertEquals(listOf(embed), state.messages.single().embeds)
        state = gateway(state, MessagingGatewayMutation.Created(message("02", "authoritative")))
        state = gateway(state, MessagingGatewayMutation.Created(message("02", "authoritative")))
        assertEquals(1, state.messages.size)
        assertEquals("authoritative", state.messages.single().content)
    }

    @Test
    fun reactionEventsMaintainUniqueMembershipAndHandleRemovalVariants() {
        var state = ready(listOf(message("01")))
        repeat(2) { state = gateway(state, MessagingGatewayMutation.ReactionAdded("channel", "01", "😀", "u1")) }
        state = gateway(state, MessagingGatewayMutation.ReactionAdded("channel", "01", "😀", "u2"))
        assertEquals(setOf("u1", "u2"), state.messages.single().reactions.single().userIds)

        state = gateway(state, MessagingGatewayMutation.ReactionRemoved("channel", "01", "😀", "u1"))
        assertEquals(setOf("u2"), state.messages.single().reactions.single().userIds)
        state = gateway(state, MessagingGatewayMutation.ReactionRemovedAll("channel", "01", "😀"))
        assertTrue(state.messages.single().reactions.isEmpty())
        state = gateway(
            state.copy(
                messages = listOf(
                    message("01").copy(
                        reactions = listOf(
                            MessageReaction("a", setOf("u")),
                            MessageReaction("b", setOf("u"))
                        )
                    )
                )
            ),
            MessagingGatewayMutation.ReactionsCleared("channel", "01"),
        )
        assertTrue(state.messages.single().reactions.isEmpty())
    }

    @Test
    fun optimisticSendCommitRollbackDuplicateTokenAndWrongOwnerAreHandled() {
        val base = ready(listOf(message("01")))
        val token = token("send", OptimisticMutationToken.Kind.SEND)
        val optimistic = reduce(base, TimelineAction.OptimisticSend(token, message("temp", nonce = "nonce")))
        assertEquals(listOf("01", "temp"), optimistic.messages.map(Message::id))
        assertSame(optimistic, reduce(optimistic, TimelineAction.OptimisticSend(token, message("other"))))
        assertSame(
            optimistic,
            reduce(
                optimistic,
                TimelineAction.OptimisticSend(
                    token(
                        "wrong",
                        OptimisticMutationToken.Kind.SEND,
                        TimelineOwner("other", 2)
                    ), message("x")
                )
            ),
        )
        assertEquals(base.messages, reduce(optimistic, TimelineAction.RollbackOptimistic(token)).messages)

        val resent = reduce(base, TimelineAction.OptimisticSend(token, message("temp", nonce = "nonce")))
        val committed = reduce(resent, TimelineAction.CommitOptimistic(token, message("02", "server", nonce = "nonce")))
        assertEquals(listOf("01", "02"), committed.messages.map(Message::id))
        assertTrue(committed.rollbacks.isEmpty())
    }

    @Test
    fun gatewayNonceReconcilesOptimisticSendAndRemovesRollback() {
        val token = token("send", OptimisticMutationToken.Kind.SEND)
        val optimistic = reduce(ready(), TimelineAction.OptimisticSend(token, message("temp", nonce = "same")))
        val reconciled = gateway(optimistic, MessagingGatewayMutation.Created(message("10", "server", nonce = "same")))
        assertEquals(listOf("10"), reconciled.messages.map(Message::id))
        assertTrue(reconciled.rollbacks.isEmpty())
    }

    @Test
    fun optimisticEditPinReactionAndDeleteRollbackRestorePriorState() {
        val original = message("01").copy(reactions = listOf(MessageReaction("😀", setOf("u1"))))
        val base = ready(listOf(original))

        val edit = token("edit", OptimisticMutationToken.Kind.EDIT)
        val edited = reduce(base, TimelineAction.OptimisticEdit(edit, "01", "edited", "time"))
        assertEquals("edited", edited.messages.single().content)
        assertEquals(original, reduce(edited, TimelineAction.RollbackOptimistic(edit)).messages.single())

        val pin = token("pin", OptimisticMutationToken.Kind.PIN)
        val pinned = reduce(base, TimelineAction.OptimisticPin(pin, "01", true))
        assertTrue(pinned.messages.single().pinned)
        assertEquals(original, reduce(pinned, TimelineAction.RollbackOptimistic(pin)).messages.single())

        val reaction = token("reaction", OptimisticMutationToken.Kind.REACTION)
        val reacted = reduce(base, TimelineAction.OptimisticReaction(reaction, "01", "😀", "u2", true))
        assertEquals(setOf("u1", "u2"), reacted.messages.single().reactions.single().userIds)
        assertEquals(original, reduce(reacted, TimelineAction.RollbackOptimistic(reaction)).messages.single())

        val delete = token("delete", OptimisticMutationToken.Kind.DELETE)
        val deleted = reduce(base, TimelineAction.OptimisticDelete(delete, "01"))
        assertTrue(deleted.messages.isEmpty())
        assertEquals(listOf(original), reduce(deleted, TimelineAction.RollbackOptimistic(delete)).messages)
    }

    @Test
    fun gatewayPatchUpdatesRollbackBaselineAndAuthoritativeDeleteCancelsRollback() {
        val edit = token("edit", OptimisticMutationToken.Kind.EDIT)
        var state =
            reduce(ready(listOf(message("01", "old"))), TimelineAction.OptimisticEdit(edit, "01", "local", "time"))
        state = gateway(
            state,
            MessagingGatewayMutation.Updated("channel", "01", MessagePatch(content = MessageValueChange.Set("remote"))),
        )
        assertEquals("remote", reduce(state, TimelineAction.RollbackOptimistic(edit)).messages.single().content)

        val pin = token("pin", OptimisticMutationToken.Kind.PIN)
        state = reduce(ready(listOf(message("01"))), TimelineAction.OptimisticPin(pin, "01", true))
        state = gateway(state, MessagingGatewayMutation.Deleted("channel", "01"))
        assertTrue(state.messages.isEmpty())
        assertTrue(state.rollbacks.isEmpty())
        assertSame(state, reduce(state, TimelineAction.RollbackOptimistic(pin)))
    }

    private fun ready(
        messages: List<Message> = emptyList(),
        generation: Long = 2,
        maximum: Int = 7,
        hasMore: Boolean = false,
    ) = TimelineState("channel", generation, TimelinePhase.Ready, messages, hasMore, maximumMessageCount = maximum)

    private fun message(
        id: String,
        content: String = "old",
        channel: String = "channel",
        nonce: String? = null,
    ) = Message(id, nonce, channel, MessageAuthor("author", MessageAuthor.Kind.USER, "author"), content = content)

    private fun token(
        value: String,
        kind: OptimisticMutationToken.Kind,
        tokenOwner: TimelineOwner = owner,
    ) = OptimisticMutationToken(value, tokenOwner, kind)

    private fun reduce(state: TimelineState, action: TimelineAction) = TimelineReducer.reduce(state, action)
    private fun gateway(state: TimelineState, mutation: MessagingGatewayMutation) =
        reduce(state, TimelineAction.GatewayMutation(mutation))
}

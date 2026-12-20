package com.rdxlabs.stonks.feature.gateway.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

import kotlin.test.assertTrue

class GatewayReducerTest {
    @Test
    fun messageAcknowledgementTypingAndRecipientEventsMutateStateWithoutDuplicates() {
        var state = snapshot().copy(typingUsers = emptyMap())

        state = GatewayReducer.reduce(
            state,
            GatewayEvent.MessageCreated(GatewayMessage("message-2", "channel-1", "user-1", "hello", false, null))
        )
        assertEquals("message-2", state.channels.getValue("channel-1").lastMessageId)

        state = GatewayReducer.reduce(state, GatewayEvent.ChannelAcknowledged("channel-1", "user-1", "message-2"))
        assertEquals("message-2", state.unreads.getValue(UnreadId("channel-1", "user-1")).lastMessageId)
        assertTrue(state.unreads.getValue(UnreadId("channel-1", "user-1")).mentionIds.isEmpty())

        state = GatewayReducer.reduce(state, GatewayEvent.TypingStarted("channel-1", "user-1"))
        state = GatewayReducer.reduce(state, GatewayEvent.TypingStarted("channel-1", "user-1"))
        assertEquals(setOf("user-1"), state.typingUsers.getValue("channel-1"))
        state = GatewayReducer.reduce(state, GatewayEvent.TypingStopped("channel-1", "user-1"))
        assertTrue(state.typingUsers.getValue("channel-1").isEmpty())

        state = GatewayReducer.reduce(state, GatewayEvent.GroupRecipientAdded("channel-1", "user-2"))
        state = GatewayReducer.reduce(state, GatewayEvent.GroupRecipientAdded("channel-1", "user-2"))
        assertEquals(listOf("user-1", "user-2"), state.channels.getValue("channel-1").recipientIds)
        state = GatewayReducer.reduce(state, GatewayEvent.GroupRecipientRemoved("channel-1", "user-1"))
        assertEquals(listOf("user-2"), state.channels.getValue("channel-1").recipientIds)
        assertEquals(8L, state.sequence)
    }

    @Test
    fun channelUpdatesApplyClearsAndDeletionCleansDependentState() {
        var state = snapshot()
        val replacement = channel("channel-2", serverId = "server-1").copy(name = "created")

        state = GatewayReducer.reduce(state, GatewayEvent.ChannelCreated(replacement))
        assertEquals(replacement, state.channels["channel-2"])
        assertEquals(listOf("channel-1", "channel-2"), state.servers.getValue("server-1").channelIds)
        state = GatewayReducer.reduce(
            state,
            GatewayEvent.ChannelUpdated(
                "channel-1",
                ChannelPatch(
                    name = "renamed",
                    nsfw = true,
                    clearedFields = setOf("description", "last_message_id", "owner")
                ),
            ),
        )
        val updated = state.channels.getValue("channel-1")
        assertEquals("renamed", updated.name)
        assertTrue(updated.nsfw)
        assertNull(updated.description)
        assertNull(updated.lastMessageId)
        assertNull(updated.ownerId)

        state = GatewayReducer.reduce(
            state,
            GatewayEvent.ChannelUpdated(
                "channel-1",
                ChannelPatch(
                    defaultPermissions = PermissionOverride(allow = 8, deny = 0),
                    rolePermissions = mapOf("role-1" to PermissionOverride(allow = 0, deny = 8)),
                ),
            ),
        )
        val permissionsUpdated = state.channels.getValue("channel-1")
        assertEquals(PermissionOverride(8, 0), permissionsUpdated.defaultPermissions)
        assertEquals(mapOf("role-1" to PermissionOverride(0, 8)), permissionsUpdated.rolePermissions)

        state = GatewayReducer.reduce(state, GatewayEvent.ChannelDeleted("channel-1"))
        assertFalse("channel-1" in state.channels)
        assertTrue(state.unreads.keys.none { it.channelId == "channel-1" })
        assertFalse("channel-1" in state.voiceStates)
        assertFalse("channel-1" in state.typingUsers)
        assertFalse("channel-1" in state.servers.getValue("server-1").channelIds)
        assertFalse("channel-1" in state.servers.getValue("server-1").categories.single().channelIds)
        assertEquals(4L, state.sequence)
    }

    @Test
    fun serverRoleMemberAndUserEventsApplyPatchesAndCleanup() {
        var state = snapshot().copy(
            members = snapshot().members + (MemberId("server-2", "user-1") to member("server-2", "user-1")),
        )
        val createdServer = server("server-2").copy(name = "Created")
        state = GatewayReducer.reduce(state, GatewayEvent.ServerCreated(createdServer))
        assertEquals("Created", state.servers.getValue("server-2").name)

        state = GatewayReducer.reduce(
            state,
            GatewayEvent.ServerUpdated(
                "server-1",
                ServerPatch(
                    name = "Renamed",
                    ownerId = "user-2",
                    channelIds = listOf("channel-1", "channel-2"),
                    categories = listOf(Category("category-2", "Updated", listOf("channel-2"))),
                    clearedFields = setOf("description"),
                ),
            ),
        )
        val updatedServer = state.servers.getValue("server-1")
        assertEquals("Renamed", updatedServer.name)
        assertEquals("user-2", updatedServer.ownerId)
        assertNull(updatedServer.description)
        assertEquals("category-2", updatedServer.categories.single().id)

        val role = role("role-2")
        state = GatewayReducer.reduce(state, GatewayEvent.RoleUpdated("server-1", role))
        assertEquals(role, state.servers.getValue("server-1").roles["role-2"])
        state = GatewayReducer.reduce(state, GatewayEvent.RoleDeleted("server-1", "role-1"))
        assertFalse("role-1" in state.servers.getValue("server-1").roles)
        assertFalse("role-1" in state.members.getValue(MemberId("server-1", "user-1")).roleIds)
        assertTrue("role-1" in state.members.getValue(MemberId("server-2", "user-1")).roleIds)

        val joinedMember = member("server-1", "user-2").copy(nickname = "New")
        state = GatewayReducer.reduce(state, GatewayEvent.MemberJoined(user("user-2"), joinedMember))
        assertEquals("user-2", state.users["user-2"]?.id)
        assertEquals("New", state.members[joinedMember.id]?.nickname)
        state = GatewayReducer.reduce(
            state,
            GatewayEvent.MemberUpdated(
                joinedMember.id,
                MemberPatch(
                    pronouns = "they/them",
                    roleIds = listOf("role-2"),
                    clearedFields = setOf("nickname", "timeout")
                ),
            ),
        )
        assertNull(state.members.getValue(joinedMember.id).nickname)
        assertNull(state.members.getValue(joinedMember.id).timeout)
        assertEquals("they/them", state.members.getValue(joinedMember.id).pronouns)
        state = GatewayReducer.reduce(state, GatewayEvent.MemberLeft("server-1", "user-2"))
        assertFalse(joinedMember.id in state.members)

        state = GatewayReducer.reduce(
            state,
            GatewayEvent.UserUpdated(
                "user-1",
                UserPatch(
                    username = "renamed-user",
                    online = false,
                    clearedFields = setOf("display_name", "status", "relationship")
                ),
            ),
        )
        assertEquals("renamed-user", state.currentUser.username)
        assertFalse(state.currentUser.online)
        assertNull(state.currentUser.displayName)
        assertNull(state.currentUser.status)
        assertNull(state.currentUser.relationship)
        assertEquals(state.currentUser, state.users.getValue("user-1"))

        state = GatewayReducer.reduce(state, GatewayEvent.UserPlatformWiped("user-1"))
        assertFalse("user-1" in state.users)
        assertTrue(state.members.keys.none { it.userId == "user-1" })
    }

    @Test
    fun autoAwayTransitionsKeepManualStatusAndTreatOmissionAsUnchanged() {
        val initial = snapshot()
        val id = initial.currentUser.id
        val idle = GatewayReducer.reduce(initial, GatewayEvent.UserUpdated(id, UserPatch(autoAway = true)))
        val renamed = GatewayReducer.reduce(idle, GatewayEvent.UserUpdated(id, UserPatch(displayName = "Alice")))
        val manual = GatewayReducer.reduce(
            renamed,
            GatewayEvent.UserUpdated(id, UserPatch(status = UserStatus("Available", "Busy")))
        )
        val active = GatewayReducer.reduce(manual, GatewayEvent.UserUpdated(id, UserPatch(autoAway = false)))
        val cleared = GatewayReducer.reduce(
            active,
            GatewayEvent.UserUpdated(id, UserPatch(clearedFields = setOf("StatusPresence")))
        )

        assertEquals(UserPresence.IDLE, renamed.currentUser.effectivePresence)
        assertEquals(initial.currentUser.status, renamed.currentUser.status)
        assertEquals(UserPresence.BUSY, manual.currentUser.effectivePresence)
        assertTrue(manual.currentUser.autoAway)
        assertFalse(active.currentUser.autoAway)
        assertEquals(manual.currentUser.status, active.currentUser.status)
        assertEquals(UserStatus("Available", null), cleared.currentUser.status)
        assertEquals(UserPresence.ONLINE, cleared.currentUser.effectivePresence)
        assertEquals(cleared.currentUser, cleared.users.getValue(id))
    }

    @Test
    fun livePresenceOverlaysDirectoryOnlyUsersWithoutReplacingTheirManualStatus() {
        val initial = snapshot()
        val directoryUser = user("directory-member").copy(online = false)
        val id = directoryUser.id
        val idle =
            GatewayReducer.reduce(initial, GatewayEvent.UserUpdated(id, UserPatch(online = true, autoAway = true)))
        val active = GatewayReducer.reduce(idle, GatewayEvent.UserUpdated(id, UserPatch(autoAway = false)))
        val disconnected = GatewayReducer.reduce(active, GatewayEvent.UserUpdated(id, UserPatch(online = false)))

        assertFalse(id in idle.users)
        assertEquals(UserPresence.IDLE, idle.withLivePresence(directoryUser).effectivePresence)
        assertEquals(directoryUser.status, idle.withLivePresence(directoryUser).status)
        val focusedMember = directoryUser.copy(status = UserStatus(null, "Focus"))
        assertEquals(UserPresence.FOCUS, idle.withLivePresence(focusedMember).effectivePresence)
        val blockedMember = directoryUser.copy(relationship = "BlockedOther")
        assertEquals(UserPresence.OFFLINE, idle.withLivePresence(blockedMember).effectivePresence)
        assertEquals(UserPresence.ONLINE, active.withLivePresence(directoryUser).effectivePresence)
        assertEquals(UserPresence.OFFLINE, disconnected.withLivePresence(directoryUser).effectivePresence)
    }

    @Test
    fun serverDeletionRemovesItsServerChannelsAndMembers() {
        val state = snapshot().copy(
            channels = snapshot().channels + ("other-channel" to channel("other-channel", serverId = "server-2")),
            members = snapshot().members + (MemberId("server-2", "user-1") to member("server-2", "user-1")),
        )

        val reduced = GatewayReducer.reduce(state, GatewayEvent.ServerDeleted("server-1"))

        assertFalse("server-1" in reduced.servers)
        assertFalse("channel-1" in reduced.channels)
        assertFalse(MemberId("server-1", "user-1") in reduced.members)
        assertTrue(reduced.unreads.keys.none { it.channelId == "channel-1" })
        assertFalse("channel-1" in reduced.voiceStates)
        assertFalse("channel-1" in reduced.typingUsers)
        assertTrue("other-channel" in reduced.channels)
        assertTrue(MemberId("server-2", "user-1") in reduced.members)
    }

    @Test
    fun voiceJoinLeaveMovementAndParticipantUpdatesMutateBothChannels() {
        var state = snapshot()
        val user2 = participant("user-2", joinedAt = "two")

        state = GatewayReducer.reduce(
            state,
            GatewayEvent.VoiceChannelJoined("channel-2", user2)
        )
        assertEquals(user2, state.voiceStates.getValue("channel-2").participants["user-2"])

        val moved = participant("user-1", joinedAt = "moved").copy(camera = true)
        state = GatewayReducer.reduce(state, GatewayEvent.VoiceChannelMoved("user-1", "channel-1", "channel-2", moved))
        assertFalse("user-1" in state.voiceStates.getValue("channel-1").participants)
        assertEquals(moved, state.voiceStates.getValue("channel-2").participants["user-1"])

        // Partial updates only touch the fields they carry.
        state = GatewayReducer.reduce(
            state,
            GatewayEvent.VoiceParticipantUpdated(
                "channel-2",
                VoiceParticipantPatch("user-1", receiving = false, screensharing = true),
            ),
        )
        val patched = state.voiceStates.getValue("channel-2").participants.getValue("user-1")
        assertEquals(moved.copy(receiving = false, screensharing = true), patched)

        state = GatewayReducer.reduce(state, GatewayEvent.VoiceChannelLeft("channel-2", "user-2"))
        assertFalse("user-2" in state.voiceStates.getValue("channel-2").participants)
        assertEquals(4L, state.sequence)
    }

    @Test
    fun unsupportedAndMissingTargetsAreNoOpsApartFromMonotonicSequence() {
        val state = snapshot().copy(sequence = 41)
        val unsupported = GatewayReducer.reduce(state, GatewayEvent.MessageUpdated("missing-message", "channel-1"))
        assertEquals(state.copy(sequence = 42), unsupported)

        val missingChannel =
            GatewayReducer.reduce(unsupported, GatewayEvent.ChannelUpdated("missing", ChannelPatch(name = "ignored")))
        assertEquals(unsupported.copy(sequence = 43), missingChannel)

        val missingServer = GatewayReducer.reduce(missingChannel, GatewayEvent.RoleUpdated("missing", role("role-2")))
        assertEquals(missingChannel.copy(sequence = 44), missingServer)

        val duplicateCreation = GatewayReducer.reduce(
            missingServer,
            GatewayEvent.ChannelCreated(channel("channel-1").copy(name = "replacement"))
        )
        assertEquals("replacement", duplicateCreation.channels.getValue("channel-1").name)
        assertEquals(45L, duplicateCreation.sequence)
    }

    private fun snapshot(): GatewaySnapshot {
        val user = user("user-1")
        val member = member("server-1", "user-1")
        return GatewaySnapshot(
            currentUser = user,
            users = mapOf(user.id to user),
            servers = mapOf("server-1" to server("server-1")),
            channels = mapOf("channel-1" to channel("channel-1", serverId = "server-1")),
            members = mapOf(member.id to member),
            unreads = mapOf(
                UnreadId("channel-1", "user-1") to UnreadState(
                    UnreadId("channel-1", "user-1"),
                    "message-1",
                    listOf("mention-1"),
                ),
            ),
            voiceStates = mapOf(
                "channel-1" to VoiceState("channel-1", mapOf("user-1" to participant("user-1"))),
            ),
            typingUsers = mapOf("channel-1" to setOf("user-2")),
        )
    }

    private fun user(id: String): User = User(
        id = id,
        username = "name-$id",
        discriminator = "1234",
        displayName = "Display",
        pronouns = "they/them",
        avatar = null,
        status = UserStatus("Available", "Online"),
        online = true,
        privileged = false,
        relationship = "Friend",
        botOwnerId = null,
    )

    private fun server(id: String): Server = Server(
        id = id,
        name = "Server",
        description = "Description",
        icon = null,
        banner = null,
        ownerId = "user-1",
        channelIds = listOf("channel-1"),
        categories = listOf(Category("category-1", "General", listOf("channel-1"))),
        defaultPermissions = 0,
        roles = mapOf("role-1" to role("role-1")),
    )

    private fun channel(id: String, serverId: String? = null): Channel = Channel(
        id = id,
        type = "TextChannel",
        name = "general",
        description = "Description",
        serverId = serverId,
        recipientIds = listOf("user-1"),
        lastMessageId = "message-1",
        ownerId = "user-1",
        permissions = null,
        defaultPermissions = null,
        rolePermissions = emptyMap(),
        slowmodeSeconds = null,
        nsfw = false,
    )

    private fun member(serverId: String, userId: String): Member = Member(
        id = MemberId(serverId, userId),
        nickname = "Nickname",
        pronouns = null,
        avatar = null,
        roleIds = listOf("role-1"),
        timeout = "later",
        joinedAt = "joined",
    )

    private fun role(id: String): Role = Role(
        id = id,
        name = "Role",
        rank = 1,
        colour = null,
        hoist = false,
        icon = null,
        permissions = PermissionOverride(allow = 1, deny = 2),
    )

    private fun participant(userId: String, joinedAt: String = "one"): VoiceParticipant = VoiceParticipant(
        userId = userId,
        joinedAt = joinedAt,
        receiving = true,
        publishing = false,
        screensharing = false,
        camera = false,
    )
}

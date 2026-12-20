package com.rdxlabs.stonks.feature.gateway.data.mapper

import com.rdxlabs.stonks.feature.gateway.data.dto.CategoryDto
import com.rdxlabs.stonks.feature.gateway.data.dto.ChannelDto
import com.rdxlabs.stonks.feature.gateway.data.dto.FileReferenceDto
import com.rdxlabs.stonks.feature.gateway.data.dto.MemberDto
import com.rdxlabs.stonks.feature.gateway.data.dto.MemberIdDto
import com.rdxlabs.stonks.feature.gateway.data.dto.PermissionOverrideDto
import com.rdxlabs.stonks.feature.gateway.data.dto.ReadyPayloadDto
import com.rdxlabs.stonks.feature.gateway.data.dto.RoleDto
import com.rdxlabs.stonks.feature.gateway.data.dto.ServerDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UnreadIdDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UnreadStateDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UserDto
import com.rdxlabs.stonks.feature.gateway.data.dto.UserStatusDto
import com.rdxlabs.stonks.feature.gateway.data.dto.VoiceParticipantDto
import com.rdxlabs.stonks.feature.gateway.data.dto.VoiceStateDto
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.UnreadId
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GatewayModelMapperTest {
    @Test
    fun mapsAndIndexesACompleteReadySnapshot() {
        val currentUser = userDto("current", "current-user", online = false)
        val readyUser = userDto("user-1", "alice", online = false)
        val ready = ReadyPayloadDto(
            users = listOf(readyUser),
            servers = listOf(
                ServerDto(
                    id = "server-1",
                    name = "Server",
                    description = "Description",
                    icon = fileDto("icon-1", "icons"),
                    banner = fileDto("banner-1", "banners"),
                    owner = "user-1",
                    channels = listOf("channel-1"),
                    categories = listOf(CategoryDto("category-1", "General", listOf("channel-1"))),
                    defaultPermissions = 31,
                    roles = mapOf(
                        "role-1" to RoleDto(
                            name = "Admin",
                            rank = 2,
                            colour = "#ffffff",
                            hoist = true,
                            icon = fileDto("role-icon", "icons"),
                            permissions = PermissionOverrideDto(a = 7, d = 8),
                        ),
                    ),
                ),
            ),
            channels = listOf(
                ChannelDto(
                    id = "channel-1",
                    type = "TextChannel",
                    name = "general",
                    description = "Chat",
                    server = "server-1",
                    recipients = listOf("user-1"),
                    lastMessageId = "message-1",
                    owner = "user-1",
                    permissions = 15,
                    defaultPermissions = PermissionOverrideDto(a = 1, d = 2),
                    rolePermissions = mapOf("role-1" to PermissionOverrideDto(a = 3, d = 4)),
                    slowmode = 5,
                    nsfw = true,
                ),
            ),
            members = listOf(
                MemberDto(
                    id = MemberIdDto("server-1", "user-1"),
                    nickname = "Ali",
                    pronouns = "she/her",
                    avatar = fileDto("member-avatar", "avatars"),
                    roles = listOf("role-1"),
                    timeout = "later",
                    joinedAt = "2025-01-01T00:00:00Z",
                ),
            ),
            unreads = listOf(UnreadStateDto(UnreadIdDto("channel-1", "user-1"), "message-1", listOf("mention-1"))),
            voiceStates = listOf(
                VoiceStateDto(
                    id = "voice-1",
                    participants = listOf(
                        VoiceParticipantDto(
                            id = "user-1",
                            joinedAt = JsonPrimitive("1700000000"),
                            receiving = true,
                            publishing = true,
                            screensharing = true,
                            camera = true,
                        ),
                    ),
                ),
            ),
        )

        val snapshot = GatewayModelMapper.snapshot(currentUser, ready)

        assertTrue(snapshot.currentUser.online, "the authenticated user is normalized online")
        assertEquals("owner-current", snapshot.currentUser.botOwnerId)
        assertEquals(setOf("user-1"), snapshot.users.keys)
        assertFalse(snapshot.users.getValue("user-1").online)
        assertEquals("owner-user-1", snapshot.users.getValue("user-1").botOwnerId)
        assertEquals("image/png", snapshot.users.getValue("user-1").avatar?.contentType)

        val server = snapshot.servers.getValue("server-1")
        assertEquals("category-1", server.categories.single().id)
        assertEquals("role-1", server.roles.getValue("role-1").id)
        assertEquals(7L, server.roles.getValue("role-1").permissions.allow)
        assertEquals(8L, server.roles.getValue("role-1").permissions.deny)

        val channel = snapshot.channels.getValue("channel-1")
        assertEquals(1L, channel.defaultPermissions?.allow)
        assertEquals(4L, channel.rolePermissions.getValue("role-1").deny)
        assertEquals(5L, channel.slowmodeSeconds)

        val member = snapshot.members.getValue(MemberId("server-1", "user-1"))
        assertEquals("Ali", member.nickname)
        assertEquals("2025-01-01T00:00:00Z", member.joinedAt)
        assertEquals(listOf("mention-1"), snapshot.unreads.getValue(UnreadId("channel-1", "user-1")).mentionIds)

        val participant = snapshot.voiceStates.getValue("voice-1").participants.getValue("user-1")
        assertEquals("1700000000", participant.joinedAt)
        assertTrue(participant.receiving)
        assertTrue(participant.publishing)
        assertTrue(participant.screensharing)
        assertTrue(participant.camera)
        assertEquals(0L, snapshot.sequence)
    }

    @Test
    fun mapsAutoAwayForReadyUsersIncludingCurrentUser() {
        val currentUser = userDto("self", "alice", online = false)
        val ready = ReadyPayloadDto(
            users = listOf(currentUser.copy(online = true, autoAway = true), userDto("friend", "bob", online = true)),
            servers = emptyList(),
            channels = emptyList(),
            members = emptyList(),
            unreads = emptyList(),
            voiceStates = emptyList(),
        )

        val snapshot = GatewayModelMapper.snapshot(currentUser, ready)

        assertTrue(snapshot.currentUser.autoAway)
        assertTrue(snapshot.users.getValue("self").autoAway)
        assertFalse(snapshot.users.getValue("friend").autoAway)
        assertEquals("Online", snapshot.currentUser.status?.presence)

        val legacyReady = ready.copy(users = listOf(currentUser))
        assertFalse(GatewayModelMapper.snapshot(currentUser, legacyReady).currentUser.autoAway)
    }

    @Test
    fun normalizesNullCategoriesAndInvalidBotMetadata() {
        val server = GatewayModelMapper.server(ServerDto("server-1", "Server", owner = "owner", categories = null))
        val scalarBot = GatewayModelMapper.user(UserDto("user-1", "alice", bot = JsonPrimitive("not-an-object")))
        val ownerlessBot =
            GatewayModelMapper.user(UserDto("user-2", "bob", bot = buildJsonObject { put("name", "bot") }))

        assertTrue(server.categories.isEmpty())
        assertNull(scalarBot.botOwnerId)
        assertNull(ownerlessBot.botOwnerId)
    }

    @Test
    fun mapsNumericVoiceTimestampToItsCanonicalText() {
        val participant = GatewayModelMapper.voiceParticipant(
            VoiceParticipantDto(id = "user-1", joinedAt = JsonPrimitive(1700000000)),
        )

        assertEquals("1700000000", participant.joinedAt)
    }

    private fun userDto(id: String, username: String, online: Boolean): UserDto = UserDto(
        id = id,
        username = username,
        discriminator = "1234",
        displayName = username.replaceFirstChar { it.uppercase() },
        pronouns = "they/them",
        avatar = fileDto("avatar-$id", "avatars"),
        status = UserStatusDto("Busy", "Online"),
        online = online,
        privileged = true,
        relationship = "Friend",
        bot = buildJsonObject { put("owner", "owner-$id") },
    )

    private fun fileDto(id: String, tag: String): FileReferenceDto = FileReferenceDto(id, tag, "image/png")
}

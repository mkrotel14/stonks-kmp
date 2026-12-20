package com.rdxlabs.stonks.feature.gateway.data.protocol

import com.rdxlabs.stonks.feature.gateway.domain.model.GatewayEvent
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.UserStatus
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageEmbed
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageValueChange
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GatewayProtocolDecoderTest {
    private val decoder = GatewayProtocolDecoder(Json { ignoreUnknownKeys = true; explicitNulls = false })

    @Test
    fun decodesCompleteReadyPayload() {
        val message = decoder.decode(
            """
            {
              "type":"Ready",
              "users":[{
                "_id":"user-1","username":"alice","discriminator":"1234","display_name":"Alice",
                "pronouns":"she/her","avatar":{"_id":"avatar-1","tag":"avatars","content_type":"image/png"},
                "status":{"text":"Working","presence":"Online"},"online":true,"privileged":true,
                "relationship":"Friend","bot":{"owner":"owner-1"}
              }],
              "servers":[{
                "_id":"server-1","name":"Server","description":"Description","owner":"user-1",
                "icon":{"_id":"icon-1","tag":"icons"},"banner":{"_id":"banner-1","tag":"banners"},
                "channels":["channel-1"],"categories":[{"id":"category-1","title":"General","channels":["channel-1"]}],
                "default_permissions":7,"roles":{"role-1":{"name":"Admin","rank":1,"colour":"#fff","hoist":true,"permissions":{"a":3,"d":4}}}
              }],
              "channels":[{
                "_id":"channel-1","channel_type":"TextChannel","name":"general","description":"Chat",
                "server":"server-1","recipients":["user-1"],"last_message_id":"message-1","owner":"user-1",
                "permissions":5,"default_permissions":{"a":1,"d":2},"role_permissions":{"role-1":{"a":7,"d":8}},
                "slowmode":10,"nsfw":true
              }],
              "members":[{
                "_id":{"server":"server-1","user":"user-1"},"nickname":"Ali","pronouns":"she/her",
                "avatar":{"_id":"member-avatar","tag":"avatars"},"roles":["role-1"],
                "timeout":"2026-01-01T00:00:00Z","joined_at":"2025-01-01T00:00:00Z"
              }],
              "channel_unreads":[{"_id":{"channel":"channel-1","user":"user-1"},"last_id":"message-1","mentions":["message-1"]}],
              "voice_states":[{"id":"voice-1","participants":[{
                "id":"user-1","joined_at":"1700000000","is_receiving":true,"is_publishing":true,
                "screensharing":true,"camera":true
              }]}],
              "ignored":"forward-compatible"
            }
            """.trimIndent(),
        ).single()

        val ready = assertIs<GatewayProtocolMessage.Ready>(message)
        assertEquals("alice", ready.payload.users.single().username)
        assertEquals("owner-1", ready.payload.users.single().bot?.jsonObject?.get("owner")?.jsonPrimitive?.content)
        assertEquals(listOf("channel-1"), ready.payload.servers.single().categories?.single()?.channels)
        assertEquals(7L, ready.payload.channels.single().rolePermissions.getValue("role-1").a)
        assertEquals("user-1", ready.payload.members.single().id.user)
        assertEquals(listOf("message-1"), ready.payload.unreads.single().mentions)
        assertEquals("1700000000", ready.payload.voiceStates.single().participants.single().joinedAt?.content)
        assertNull(ready.currentUser)
    }

    @Test
    fun decodesOptionalAutoAwayOnReadyUsers() {
        val ready = assertIs<GatewayProtocolMessage.Ready>(
            decoder.decode(
                """
            {"type":"Ready","users":[
                {"_id":"idle","username":"alice","auto_away":true},
                {"_id":"active","username":"bob","auto_away":false},
                {"_id":"legacy","username":"charlie"}
            ],"servers":[],"channels":[],"members":[],"channel_unreads":[],"voice_states":[]}
            """.trimIndent(),
            ).single()
        )

        assertEquals(listOf(true, false, false), ready.payload.users.map { it.autoAway })
    }

    @Test
    fun decodesAutoAwayWithoutConflatingFalseAndAbsent() {
        fun userUpdate(data: String) = assertIs<GatewayEvent.UserUpdated>(
            event(
                """{"type":"UserUpdate","id":"user-1","data":$data}""",
            )
        ).patch

        assertEquals(true, userUpdate("""{"auto_away":true}""").autoAway)
        assertEquals(false, userUpdate("""{"auto_away":false}""").autoAway)
        val legacy = userUpdate("""{"online":true,"status":{"text":"Working","presence":"Busy"}}""")
        assertNull(legacy.autoAway)
        assertEquals(UserStatus("Working", "Busy"), legacy.status)
        assertNull(userUpdate("""{"auto_away":"false"}""").autoAway)
    }

    @Test
    fun decodesControlMessages() {
        assertIs<GatewayProtocolMessage.Authenticated>(decoder.decode("""{"type":"Authenticated"}""").single())
        assertEquals(
            GatewayProtocolMessage.AuthenticationError("bad token"),
            decoder.decode("""{"type":"Error","error":"bad token"}""").single(),
        )
        assertIs<GatewayProtocolMessage.LoggedOut>(decoder.decode("""{"type":"Logout"}""").single())
        assertIs<GatewayProtocolMessage.Pong>(decoder.decode("""{"type":"Pong"}""").single())
    }

    @Test
    fun decodesMessageAndReactionDiscriminatorsWithAliases() {
        assertEquals(
            GatewayEvent.MessageCreated(
                com.rdxlabs.stonks.feature.gateway.domain.model.GatewayMessage(
                    "message-1", "channel-1", "user-1", "hello", true, "yesterday",
                ),
            ),
            event("""{"type":"Message","_id":"message-1","channel":"channel-1","author":"user-1","content":"hello","pinned":true,"edited":"yesterday"}"""),
        )
        assertEquals(
            GatewayEvent.MessageUpdated("message-1", "channel-1"),
            event("""{"type":"MessageUpdate","_id":"message-1","channel":"channel-1"}""")
        )
        assertEquals(
            GatewayEvent.MessageDeleted("message-1", "channel-1"),
            event("""{"type":"MessageDelete","id":"message-1","channel":"channel-1"}""")
        )
        assertEquals(
            GatewayEvent.MessageAppended("message-1", "channel-1"),
            event("""{"type":"MessageAppend","id":"message-1","channel":"channel-1"}""")
        )
        assertEquals(
            GatewayEvent.ReactionAdded("message-1", "channel-1", "emoji-1", "user-1"),
            event("""{"type":"MessageReact","id":"message-1","channelId":"channel-1","emojiId":"emoji-1","userId":"user-1"}""")
        )
        assertEquals(
            GatewayEvent.ReactionRemoved("message-1", "channel-1", "emoji-1", null),
            event("""{"type":"MessageUnreact","id":"message-1","channel_id":"channel-1","emoji_id":"emoji-1"}""")
        )
        assertEquals(
            GatewayEvent.ReactionCleared("message-1", "channel-1", "emoji-1"),
            event("""{"type":"MessageRemoveReaction","id":"message-1","channel":"channel-1","emoji":"emoji-1"}""")
        )
    }

    @Test
    fun messageCreateEmitsLightweightEventThenFullMessagingMutation() {
        val messages = decoder.decode(
            """{"type":"Message","_id":"message-1","channel":"channel-1","author":"user-1","content":"hello","pinned":true,"edited":"yesterday","reactions":{"wave":["user-2"]}}""",
        )

        assertEquals(2, messages.size)
        assertIs<GatewayProtocolMessage.Event>(messages[0])
        val mutation = assertIs<GatewayProtocolMessage.MessagingMutation>(messages[1]).mutation
        val created = assertIs<MessagingGatewayMutation.Created>(mutation)
        assertEquals("message-1", created.message.id)
        assertEquals("channel-1", created.message.channelId)
        assertEquals("user-1", created.message.author.id)
        assertEquals("hello", created.message.content)
        assertTrue(created.message.pinned)
        assertEquals(setOf("user-2"), created.message.reactions.single().userIds)
    }

    @Test
    fun messageUpdatePreservesSetClearAndUnchangedSemantics() {
        val mutation = messagingMutation(
            """{"type":"MessageUpdate","id":"message-1","channel":"channel-1","data":{"content":"updated","pinned":false,"flags":4},"clear":["edited","embeds"]}""",
        )
        val updated = assertIs<MessagingGatewayMutation.Updated>(mutation)

        assertEquals(MessageValueChange.Set("updated"), updated.patch.content)
        assertEquals(MessageValueChange.Set(false), updated.patch.pinned)
        assertEquals(MessageValueChange.Clear, updated.patch.editedAt)
        assertEquals(MessageValueChange.Clear, updated.patch.embeds)
        assertEquals(MessageValueChange.Unchanged, updated.patch.reactions)
        assertEquals(
            4L,
            assertIs<MessageFlags>(assertIs<MessageValueChange.Set<*>>(updated.patch.flags).value).rawBits,
        )
    }

    @Test
    fun messageAppendAndDeleteEmitDetailedMutations() {
        val appended = assertIs<MessagingGatewayMutation.EmbedsAppended>(
            messagingMutation(
                """{"type":"MessageAppend","id":"message-1","channel":"channel-1","append":{"embeds":[{"type":"Website","url":"https://example.test","title":"Example"}]}}""",
            ),
        )
        assertEquals("message-1", appended.messageId)
        assertEquals(
            MessageEmbed.Website(url = "https://example.test", title = "Example"),
            appended.embeds.single(),
        )

        assertEquals(
            MessagingGatewayMutation.Deleted("channel-1", "message-1"),
            messagingMutation("""{"type":"MessageDelete","id":"message-1","channel":"channel-1"}"""),
        )
    }

    @Test
    fun reactionAliasesAreSharedByEventsAndMessagingMutations() {
        listOf(
            """{"type":"MessageReact","_id":"message-1","channelId":"channel-1","emojiId":"wave","userId":"user-1"}""" to
                    MessagingGatewayMutation.ReactionAdded("channel-1", "message-1", "wave", "user-1"),
            """{"type":"MessageUnreact","id":"message-1","channel_id":"channel-1","emoji_id":"wave","user_id":"user-1"}""" to
                    MessagingGatewayMutation.ReactionRemoved("channel-1", "message-1", "wave", "user-1"),
            """{"type":"MessageRemoveReaction","id":"message-1","channel":"channel-1","emoji":"wave"}""" to
                    MessagingGatewayMutation.ReactionRemovedAll("channel-1", "message-1", "wave"),
        ).forEach { (payload, expected) ->
            val messages = decoder.decode(payload)
            assertEquals(2, messages.size)
            assertIs<GatewayProtocolMessage.Event>(messages[0])
            assertEquals(expected, assertIs<GatewayProtocolMessage.MessagingMutation>(messages[1]).mutation)
        }
    }

    @Test
    fun malformedMessagingDetailsKeepTheLightweightEventAndReportInvalidPayload() {
        val missingUpdateData = decoder.decode(
            """{"type":"MessageUpdate","id":"message-1","channel":"channel-1"}""",
        )
        assertEquals(
            listOf(
                GatewayProtocolMessage.Event(GatewayEvent.MessageUpdated("message-1", "channel-1")),
                GatewayProtocolMessage.InvalidPayload("MessageUpdate"),
            ),
            missingUpdateData,
        )

        val missingCreateAuthor = decoder.decode(
            """{"type":"Message","_id":"message-1","channel":"channel-1","content":"hello"}""",
        )
        assertEquals(2, missingCreateAuthor.size)
        assertIs<GatewayProtocolMessage.Event>(missingCreateAuthor[0])
        assertEquals(GatewayProtocolMessage.InvalidPayload("Message"), missingCreateAuthor[1])

        assertEquals(
            listOf(GatewayProtocolMessage.Event(GatewayEvent.MessageAppended("message-1", "channel-1"))),
            decoder.decode(
                """{"type":"MessageAppend","id":"message-1","channel":"channel-1","append":{"future":true}}""",
            ),
        )
    }

    @Test
    fun decodesChannelDiscriminatorsAndPatchAliases() {
        assertEquals(
            GatewayEvent.ChannelAcknowledged("channel-1", "user-1", "message-1"),
            event("""{"type":"ChannelAck","id":"channel-1","user":"user-1","messageId":"message-1"}""")
        )
        assertEquals(
            GatewayEvent.TypingStarted("channel-1", "user-1"),
            event("""{"type":"ChannelStartTyping","id":"channel-1","user":"user-1"}""")
        )
        assertEquals(
            GatewayEvent.TypingStopped("channel-1", "user-1"),
            event("""{"type":"ChannelStopTyping","id":"channel-1","user":"user-1"}""")
        )

        val created =
            assertIs<GatewayEvent.ChannelCreated>(event("""{"type":"ChannelCreate","_id":"channel-1","channel_type":"Group","name":"group","recipients":["user-1"]}"""))
        assertEquals("Group", created.channel.type)
        assertEquals(listOf("user-1"), created.channel.recipientIds)

        val updated =
            assertIs<GatewayEvent.ChannelUpdated>(event("""{"type":"ChannelUpdate","_id":"channel-1","data":{"name":"renamed","lastMessageId":"message-2","nsfw":true},"clear":["description"]}"""))
        assertEquals("renamed", updated.patch.name)
        assertEquals("message-2", updated.patch.lastMessageId)
        assertEquals(setOf("description"), updated.patch.clearedFields)

        val permissionsUpdated =
            assertIs<GatewayEvent.ChannelUpdated>(event("""{"type":"ChannelUpdate","_id":"channel-1","data":{"default_permissions":{"a":8,"d":0},"role_permissions":{"role-1":{"a":0,"d":8}}}}"""))
        assertEquals(PermissionOverride(8, 0), permissionsUpdated.patch.defaultPermissions)
        assertEquals(mapOf("role-1" to PermissionOverride(0, 8)), permissionsUpdated.patch.rolePermissions)
        assertEquals(GatewayEvent.ChannelDeleted("channel-1"), event("""{"type":"ChannelDelete","id":"channel-1"}"""))
        assertEquals(
            GatewayEvent.GroupRecipientAdded("channel-1", "user-2"),
            event("""{"type":"ChannelGroupJoin","id":"channel-1","user":"user-2"}""")
        )
        assertEquals(
            GatewayEvent.GroupRecipientRemoved("channel-1", "user-2"),
            event("""{"type":"ChannelGroupLeave","id":"channel-1","user":"user-2"}""")
        )
    }

    @Test
    fun decodesServerRoleUserAndMemberDiscriminators() {
        val serverCreated =
            assertIs<GatewayEvent.ServerCreated>(event("""{"type":"ServerCreate","id":"server-1","server":{"_id":"server-1","name":"Server","owner":"user-1","channels":["channel-1"]},"channels":[{"_id":"channel-1","channel_type":"TextChannel","name":"general","server":"server-1"}],"emojis":[],"voice_states":[]}"""))
        assertEquals("server-1", serverCreated.server.id)
        assertTrue(serverCreated.server.categories.isEmpty())
        assertEquals("channel-1", serverCreated.channels.single().id)

        val serverUpdated =
            assertIs<GatewayEvent.ServerUpdated>(event("""{"type":"ServerUpdate","id":"server-1","data":{"name":"New","channels":["channel-1"],"categories":[{"id":"cat-1","title":"One"}]},"clear":["description"]}"""))
        assertEquals("New", serverUpdated.patch.name)
        assertEquals(listOf("channel-1"), serverUpdated.patch.channelIds)
        assertEquals("cat-1", serverUpdated.patch.categories?.single()?.id)
        assertEquals(GatewayEvent.ServerDeleted("server-1"), event("""{"type":"ServerDelete","id":"server-1"}"""))

        val roleUpdated =
            assertIs<GatewayEvent.RoleUpdated>(event("""{"type":"ServerRoleUpdate","id":"server-1","roleId":"role-1","data":{"name":"Admin","permissions":{"a":7,"d":2}}}"""))
        assertEquals("role-1", roleUpdated.role.id)
        assertEquals(7L, roleUpdated.role.permissions.allow)
        assertEquals(
            GatewayEvent.RoleDeleted("server-1", "role-1"),
            event("""{"type":"ServerRoleDelete","id":"server-1","role_id":"role-1"}""")
        )

        val userUpdated =
            assertIs<GatewayEvent.UserUpdated>(event("""{"type":"UserUpdate","id":"user-1","data":{"displayName":"Alice","online":true},"clear":["relationship"]}"""))
        assertEquals("Alice", userUpdated.patch.displayName)
        assertEquals(setOf("relationship"), userUpdated.patch.clearedFields)

        val joinedWithUser =
            assertIs<GatewayEvent.MemberJoined>(event("""{"type":"ServerMemberJoin","id":"server-1","user":{"_id":"user-2","username":"bob"},"member":{"nickname":"B","roles":["role-1"]}}"""))
        assertEquals("user-2", joinedWithUser.user?.id)
        assertEquals(MemberId("server-1", "user-2"), joinedWithUser.member.id)
        val joinedById =
            assertIs<GatewayEvent.MemberJoined>(event("""{"type":"ServerMemberJoin","id":"server-1","user":"user-3","member":{}}"""))
        assertNull(joinedById.user)
        assertEquals("user-3", joinedById.member.id.userId)

        val memberUpdated =
            assertIs<GatewayEvent.MemberUpdated>(event("""{"type":"ServerMemberUpdate","id":{"server":"server-1","user":"user-2"},"data":{"roles":["role-2"],"timeout":"later"},"clear":["nickname"]}"""))
        assertEquals(MemberId("server-1", "user-2"), memberUpdated.memberId)
        assertEquals(listOf("role-2"), memberUpdated.patch.roleIds)
        assertEquals(
            GatewayEvent.MemberLeft("server-1", "user-2"),
            event("""{"type":"ServerMemberLeave","id":"server-1","user":"user-2"}""")
        )
        assertEquals(
            GatewayEvent.UserPlatformWiped("user-2"),
            event("""{"type":"UserPlatformWipe","userId":"user-2"}""")
        )
    }

    @Test
    fun decodesVoiceDiscriminatorsAndNumericTimestamps() {
        val joined =
            assertIs<GatewayEvent.VoiceChannelJoined>(event("""{"type":"VoiceChannelJoin","id":"voice-1","state":{"id":"user-1","joined_at":1700000000,"is_receiving":true}}"""))
        assertEquals("voice-1", joined.channelId)
        assertEquals("user-1", joined.participant.userId)
        assertEquals("1700000000", joined.participant.joinedAt)
        assertTrue(joined.participant.receiving)
        assertEquals(
            GatewayEvent.VoiceChannelLeft("voice-1", "user-1"),
            event("""{"type":"VoiceChannelLeave","id":"voice-1","user":"user-1"}""")
        )

        val moved =
            assertIs<GatewayEvent.VoiceChannelMoved>(event("""{"type":"VoiceChannelMove","user":"user-1","from":"voice-1","to":"voice-2","state":{"joined_at":"1700000001","camera":true}}"""))
        assertEquals("voice-1", moved.fromChannelId)
        assertEquals("voice-2", moved.toChannelId)
        assertTrue(moved.participant.camera)

        val updated =
            assertIs<GatewayEvent.VoiceParticipantUpdated>(event("""{"type":"UserVoiceStateUpdate","id":"user-1","channel_id":"voice-2","data":{"joined_at":"1700000002","screensharing":true}}"""))
        assertEquals("voice-2", updated.channelId)
        assertEquals("user-1", updated.patch.userId)
        assertEquals("1700000002", updated.patch.joinedAt)
        assertEquals(true, updated.patch.screensharing)

        // Partial updates carry only the changed fields; everything else is absent.
        val publishOnly =
            assertIs<GatewayEvent.VoiceParticipantUpdated>(event("""{"type":"UserVoiceStateUpdate","id":"user-1","channel_id":"voice-2","data":{"is_publishing":true}}"""))
        assertEquals(true, publishOnly.patch.publishing)
        assertNull(publishOnly.patch.joinedAt)
        assertNull(publishOnly.patch.camera)
    }

    @Test
    fun bulkFlattensChildrenInEventThenMutationOrderAndReportsMalformedChildren() {
        val messages = decoder.decode(
            """{"type":"Bulk","v":[{"type":"MessageDelete","id":"message-1","channel":"channel-1"},{"type":"Unknown","value":1},{"type":"MessageReact","id":"message-2","channel":"channel-1","emoji":"wave","user":"user-1"},42,{"type":"Authenticated"}]}""",
        )

        assertEquals(6, messages.size)
        assertEquals(
            GatewayProtocolMessage.Event(GatewayEvent.MessageDeleted("message-1", "channel-1")),
            messages[0],
        )
        assertEquals(
            GatewayProtocolMessage.MessagingMutation(MessagingGatewayMutation.Deleted("channel-1", "message-1")),
            messages[1],
        )
        assertEquals(
            GatewayProtocolMessage.Event(GatewayEvent.ReactionAdded("message-2", "channel-1", "wave", "user-1")),
            messages[2],
        )
        assertEquals(
            GatewayProtocolMessage.MessagingMutation(
                MessagingGatewayMutation.ReactionAdded("channel-1", "message-2", "wave", "user-1"),
            ),
            messages[3],
        )
        assertEquals(GatewayProtocolMessage.InvalidPayload("Bulk"), messages[4])
        assertIs<GatewayProtocolMessage.Authenticated>(messages[5])
    }

    @Test
    fun unknownPayloadsAreIgnoredAndMalformedRecognizedPayloadsAreReported() {
        assertTrue(decoder.decode("{}").isEmpty())
        assertTrue(decoder.decode("""{"type":"FutureEvent","id":"one"}""").isEmpty())

        listOf("not json", "[]").forEach { payload ->
            assertEquals(GatewayProtocolMessage.InvalidPayload(null), decoder.decode(payload).single())
        }
        listOf(
            "Ready" to """{"type":"Ready","users":[]}""",
            "Message" to """{"type":"Message","_id":"message-1","channel":""}""",
            "ServerRoleUpdate" to """{"type":"ServerRoleUpdate","id":"server-1","role_id":"role-1"}""",
            "VoiceChannelMove" to """{"type":"VoiceChannelMove","user":"user-1","from":"one","to":"two"}""",
        ).forEach { (type, payload) ->
            assertEquals(GatewayProtocolMessage.InvalidPayload(type), decoder.decode(payload).single())
        }
    }

    private fun event(payload: String): GatewayEvent = decoder.decode(payload)
        .filterIsInstance<GatewayProtocolMessage.Event>()
        .single()
        .event

    private fun messagingMutation(payload: String): MessagingGatewayMutation = decoder.decode(payload)
        .filterIsInstance<GatewayProtocolMessage.MessagingMutation>()
        .single()
        .mutation
}

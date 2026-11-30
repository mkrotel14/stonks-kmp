@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.messaging.data

import com.rdxlabs.stonks.feature.messaging.data.dto.MessageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedSpecialDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageFileMetadataDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessagePageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageSystemDto
import com.rdxlabs.stonks.feature.messaging.data.mapper.MessageRequestMapper
import com.rdxlabs.stonks.feature.messaging.data.mapper.MessageResponseMapper
import com.rdxlabs.stonks.feature.messaging.data.mapper.toDomain
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageEmbed
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageInteractions
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSort
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSystemEvent
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.ReplyIntent
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.SendableEmbed
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessageDtoAndMapperTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun protocolAliasesAndBothMessagePageShapesRoundTrip() {
        val aliased = json.decodeFromString<MessageDto>(
            """{"id":"m","channel":"c","author":"u","roleMentions":["r"],"interactions":{"restrictReactions":true}}""",
        )
        assertEquals("m", aliased.id)
        assertEquals(listOf("r"), aliased.roleMentions)
        assertTrue(aliased.interactions.restrictReactions)

        val arrayPage = json.decodeFromString<MessagePageDto>("[${MessagingDataTestFixtures.MESSAGE_JSON}]")
        assertEquals(false, arrayPage.includesReferences)
        assertEquals(1, arrayPage.messages.size)
        assertIs<kotlinx.serialization.json.JsonArray>(json.parseToJsonElement(json.encodeToString(arrayPage)))

        val envelope = json.decodeFromString<MessagePageDto>(
            """{"messages":[${MessagingDataTestFixtures.MESSAGE_JSON}],"users":[],"members":[]}""",
        )
        assertTrue(envelope.includesReferences)
        assertIs<kotlinx.serialization.json.JsonObject>(json.parseToJsonElement(json.encodeToString(envelope)))
    }

    @Test
    fun knownAndUnknownProtocolVariantsDecodeEncodeAndMapDeterministically() {
        val system = json.decodeFromString<MessageSystemDto>(
            """{"type":"future_event","by":"actor","count":2,"nested":{"safe":true}}""",
        )
        val unknownSystem = assertIs<MessageSystemDto.Unknown>(system)
        assertEquals("actor", unknownSystem.attributes["by"])
        assertEquals("2", unknownSystem.attributes["count"])
        assertEquals("{\"safe\":true}", unknownSystem.attributes["nested"])
        assertEquals(
            system,
            json.decodeFromString(
                MessageSystemDto.serializer(),
                json.encodeToString(MessageSystemDto.serializer(), system)
            ),
        )

        val metadata = json.decodeFromString<MessageFileMetadataDto>("""{"type":"Archive","format":"zip"}""")
        assertEquals(MessageFileMetadataDto.Unknown("Archive", mapOf("format" to "zip")), metadata)
        assertEquals(
            metadata,
            json.decodeFromString(
                MessageFileMetadataDto.serializer(),
                json.encodeToString(MessageFileMetadataDto.serializer(), metadata),
            ),
        )

        val embed = json.decodeFromString<MessageEmbedDto>("""{"type":"Future","value":"x"}""")
        assertIs<MessageEmbedDto.Unknown>(embed)
        assertEquals(MessageEmbed.None, embed.toDomain())

        val special = json.decodeFromString<MessageEmbedSpecialDto>("""{"type":"FutureMedia","id":"42"}""")
        assertEquals(
            MessageEmbed.Special.Unknown("FutureMedia", mapOf("id" to "42")),
            MessageEmbedDto.Website(special = special).toDomain().let { assertIs<MessageEmbed.Website>(it).special },
        )

        assertEquals(
            MessageSystemDto.Text("hello"),
            json.decodeFromString<MessageSystemDto>("""{"type":"text","content":"hello"}""")
        )
        assertEquals(
            MessageFileMetadataDto.Audio,
            json.decodeFromString<MessageFileMetadataDto>("""{"type":"Audio"}""")
        )
        assertEquals(MessageEmbedSpecialDto.Gif, json.decodeFromString<MessageEmbedSpecialDto>("""{"type":"GIF"}"""))
        assertFailsWith<SerializationException> { json.decodeFromString<MessageSystemDto>("{}") }
    }

    @Test
    fun requestMapperCoversHistoryNearbySearchSendEditAndReactionRemoval() {
        val history = MessageRequestMapper.query(MessageQuery.History("before", "after", MessageSort.OLDEST, 25))
        assertEquals(25, history.limit)
        assertEquals("before", history.before)
        assertEquals("after", history.after)
        assertEquals("Oldest", history.sort?.name)
        assertEquals(true, history.includeUsers)

        val nearby = MessageRequestMapper.query(MessageQuery.Nearby("middle", 9))
        assertEquals("middle", nearby.nearby)
        assertNull(nearby.sort)

        val search = MessageRequestMapper.search(MessageSearchRequest("stonks", true, "b", "a", MessageSort.LATEST, 8))
        assertEquals("stonks", search.query)
        assertEquals(true, search.pinned)
        assertEquals("Latest", search.sort.name)
        assertEquals(true, search.includeUsers)

        val send = MessageRequestMapper.send(
            SendMessageRequest(
                channelId = "channel",
                content = "hello",
                attachmentIds = listOf("file"),
                replies = listOf(ReplyIntent("reply", true, false)),
                embeds = listOf(SendableEmbed(title = "title", mediaFileId = "media")),
                masquerade = MessageMasquerade("mask", "avatar", "red"),
                interactions = MessageInteractions(linkedSetOf("🔥", "✅"), true),
                flags = MessageFlags(7),
                idempotencyKey = "key",
                nonce = "nonce",
            ),
        )
        assertEquals(listOf("file"), send.attachments)
        assertEquals(false, send.replies?.single()?.failIfNotExists)
        assertEquals("media", send.embeds?.single()?.media)
        assertEquals(listOf("🔥", "✅"), send.interactions?.reactions)
        assertEquals(7, send.flags)

        val empty = MessageRequestMapper.send(SendMessageRequest("channel", idempotencyKey = "key"))
        assertNull(empty.attachments)
        assertNull(empty.replies)
        assertNull(empty.embeds)
        assertEquals(0, empty.flags)

        assertEquals(emptyList(), MessageRequestMapper.edit(EditMessageRequest(embeds = emptyList())).embeds)
        assertNull(MessageRequestMapper.removeReaction(ReactionRemoval.CurrentUser).userId)
        assertEquals("user", MessageRequestMapper.removeReaction(ReactionRemoval.User("user")).userId)
        assertEquals(true, MessageRequestMapper.removeReaction(ReactionRemoval.AllUsers).removeAll)
        assertEquals(listOf("a", "b"), MessageRequestMapper.bulkDelete(listOf("a", "b")).ids)
    }

    @Test
    fun responseMapperResolvesEnvelopeInlineWebhookSystemFallbacksAndHasMore() {
        val userJson =
            """{"_id":"user","username":"ada","discriminator":"0001","display_name":"Ada","relationship":"None","online":true}"""
        val memberJson =
            """{"_id":{"server":"server","user":"user"},"joined_at":"now","nickname":"Countess","roles":["role"]}"""
        val page = json.decodeFromString<MessagePageDto>(
            """{"messages":[${MessagingDataTestFixtures.MESSAGE_JSON}],"users":[$userJson],"members":[$memberJson]}""",
        )
        val mapped = MessageResponseMapper.page(page, 1)
        assertTrue(mapped.hasMore)
        assertEquals("ada", mapped.messages.single().author.username)
        assertEquals("Countess", mapped.messages.single().author.memberNickname)

        val inlineWins = json.decodeFromString<MessageDto>(
            """{"_id":"m","channel":"c","author":"user","user":{"_id":"user","username":"inline","discriminator":"1","relationship":"None","online":true}}""",
        )
        assertEquals("inline", MessageResponseMapper.message(inlineWins).author.username)
        assertEquals("Unknown user", MessageResponseMapper.message(MessagingDataTestFixtures.message()).author.username)

        val webhook = MessageResponseMapper.message(
            json.decodeFromString("""{"_id":"m","channel":"c","author":"hook","webhook":{"name":"Robot","avatar":"avatar"}}"""),
        )
        assertEquals("WEBHOOK", webhook.author.kind.name)
        assertEquals("Robot", webhook.author.username)

        val system = MessageResponseMapper.message(
            json.decodeFromString("""{"_id":"m","channel":"c","system":{"type":"user_joined","id":"user"}}"""),
        )
        assertEquals("SYSTEM", system.author.kind.name)
        assertIs<MessageSystemEvent.UserJoined>(system.system)

        assertFailsWith<IllegalArgumentException> { MessageResponseMapper.page(page, 0) }
        assertFailsWith<IllegalArgumentException> { MessageResponseMapper.message(MessageDto("bad", channel = "c")) }
    }
}

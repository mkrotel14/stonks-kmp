@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.mapper

import com.rdxlabs.stonks.feature.community.data.dto.CreatedRoleDto
import com.rdxlabs.stonks.feature.community.data.dto.CreatedRoleValueDto
import com.rdxlabs.stonks.feature.community.data.dto.InviteDto
import com.rdxlabs.stonks.feature.community.data.dto.InviteListDto
import com.rdxlabs.stonks.feature.community.data.dto.InvitePreviewDto
import com.rdxlabs.stonks.feature.community.data.dto.JoinedInviteDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberDirectoryDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionOverrideDto
import com.rdxlabs.stonks.feature.community.data.dto.RoleDto
import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelKind
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.model.ResolvedInvite
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class CommunityMappersTest {
    private val fixture = CommunityTestFixtures

    @Test
    fun mapsEverySimpleRequest() {
        assertEquals(
            "Text",
            CommunityRequestMapper.createChannel(ChannelCreateRequest(ChannelKind.TEXT, "general", "chat", true)).type,
        )
        assertEquals(
            "Voice",
            CommunityRequestMapper.createChannel(ChannelCreateRequest(ChannelKind.VOICE, "voice")).type,
        )
        assertEquals("Admin", CommunityRequestMapper.createRole(RoleCreateRequest("Admin")).name)
        val ban = CommunityRequestMapper.banMember(BanMemberRequest("spam", 60))
        assertEquals("spam", ban.reason)
        assertEquals(60, ban.deleteMessageSeconds)
        val invite = CommunityRequestMapper.createInvite(CreateInviteRequest(5, "tomorrow"))
        assertEquals(5, invite.maximumUses)
        assertEquals("tomorrow", invite.expires)
        val rolePermissions = CommunityRequestMapper.rolePermissions(
            SetRolePermissionsRequest("ignored-by-body", PermissionOverride(11, 4)),
        )
        assertEquals(11, rolePermissions.permissions.allow)
        assertEquals(4, rolePermissions.permissions.deny)
        assertEquals(99, CommunityRequestMapper.defaultServerPermissions(99).permissions)
    }

    @Test
    fun mapsSetClearAndUnchangedForEveryChannelAndServerField() {
        val channel = CommunityRequestMapper.updateChannel(
            ChannelUpdateRequest(
                name = FieldUpdate.Set("renamed"),
                description = FieldUpdate.Clear,
                iconFileId = FieldUpdate.Set("icon"),
                nsfw = FieldUpdate.Clear,
                slowmodeSeconds = FieldUpdate.Clear,
            ),
        )
        assertEquals("renamed", channel.name)
        assertNull(channel.description)
        assertEquals("icon", channel.icon)
        assertEquals(false, channel.nsfw)
        assertNull(channel.slowmode)
        assertEquals(listOf("Description", "Slowmode"), channel.remove)

        val server = CommunityRequestMapper.updateServer(
            ServerUpdateRequest(
                name = FieldUpdate.Set("renamed"),
                description = FieldUpdate.Set("description"),
                iconFileId = FieldUpdate.Clear,
                bannerFileId = FieldUpdate.Clear,
                ownerId = FieldUpdate.Set("owner-2"),
                discoverable = FieldUpdate.Clear,
                analyticsEnabled = FieldUpdate.Set(true),
            ),
        )
        assertEquals("renamed", server.name)
        assertEquals("description", server.description)
        assertNull(server.icon)
        assertNull(server.banner)
        assertEquals("owner-2", server.owner)
        assertEquals(false, server.discoverable)
        assertEquals(true, server.analytics)
        assertEquals(listOf("Icon", "Banner"), server.remove)

        val unchanged = CommunityRequestMapper.updateServer(ServerUpdateRequest())
        assertNull(unchanged.name)
        assertNull(unchanged.discoverable)
        assertEquals(emptyList(), unchanged.remove)
        assertEquals(emptyList(), CommunityRequestMapper.updateChannel(ChannelUpdateRequest()).remove)
        assertEquals(
            listOf("Description", "Icon", "Slowmode"),
            CommunityRequestMapper.updateChannel(
                ChannelUpdateRequest(
                    description = FieldUpdate.Clear,
                    iconFileId = FieldUpdate.Clear,
                    slowmodeSeconds = FieldUpdate.Clear,
                ),
            ).remove,
        )
        assertEquals(
            listOf("Description", "Icon", "Banner"),
            CommunityRequestMapper.updateServer(
                ServerUpdateRequest(
                    description = FieldUpdate.Clear,
                    iconFileId = FieldUpdate.Clear,
                    bannerFileId = FieldUpdate.Clear,
                ),
            ).remove,
        )
        assertFailsWith<IllegalArgumentException> {
            CommunityRequestMapper.updateChannel(ChannelUpdateRequest(name = FieldUpdate.Clear))
        }
        assertFailsWith<IllegalArgumentException> {
            CommunityRequestMapper.updateServer(ServerUpdateRequest(ownerId = FieldUpdate.Clear))
        }
    }

    @Test
    fun mapsSetClearAndUnchangedForEveryRoleAndMemberField() {
        val role = CommunityRequestMapper.updateRole(
            RoleUpdateRequest(
                name = FieldUpdate.Set("Moderator"),
                colour = FieldUpdate.Clear,
                hoist = FieldUpdate.Clear,
                iconFileId = FieldUpdate.Clear,
            ),
        )
        assertEquals("Moderator", role.name)
        assertNull(role.colour)
        assertEquals(false, role.hoist)
        assertNull(role.icon)
        assertEquals(listOf("Colour", "Icon"), role.remove)
        assertFailsWith<IllegalArgumentException> {
            CommunityRequestMapper.updateRole(RoleUpdateRequest(name = FieldUpdate.Clear))
        }

        val member = CommunityRequestMapper.editMember(
            MemberEditRequest(
                nickname = FieldUpdate.Set("nick"),
                pronouns = FieldUpdate.Clear,
                avatarFileId = FieldUpdate.Clear,
                roleIds = FieldUpdate.Set(listOf("role")),
                timeoutUntil = FieldUpdate.Clear,
                canPublish = FieldUpdate.Set(true),
                canReceive = FieldUpdate.Clear,
                voiceChannelId = FieldUpdate.Clear,
            ),
        )
        assertEquals("nick", member.nickname)
        assertNull(member.pronouns)
        assertNull(member.avatar)
        assertEquals(listOf("role"), member.roles)
        assertNull(member.timeout)
        assertEquals(true, member.canPublish)
        assertNull(member.canReceive)
        assertNull(member.voiceChannel)
        assertEquals(
            listOf("Pronouns", "Avatar", "Timeout", "CanReceive", "VoiceChannel"),
            member.remove,
        )
        assertEquals(emptyList(), CommunityRequestMapper.updateRole(RoleUpdateRequest()).remove)
        assertEquals(emptyList(), CommunityRequestMapper.editMember(MemberEditRequest()).remove)
        assertEquals(
            listOf("Nickname", "Pronouns", "Avatar", "Roles", "Timeout", "CanPublish", "CanReceive", "VoiceChannel"),
            CommunityRequestMapper.editMember(
                MemberEditRequest(
                    nickname = FieldUpdate.Clear,
                    pronouns = FieldUpdate.Clear,
                    avatarFileId = FieldUpdate.Clear,
                    roleIds = FieldUpdate.Clear,
                    timeoutUntil = FieldUpdate.Clear,
                    canPublish = FieldUpdate.Clear,
                    canReceive = FieldUpdate.Clear,
                    voiceChannelId = FieldUpdate.Clear,
                ),
            ).remove,
        )
    }

    @Test
    fun mapsEveryGatewayEntityIncludingNullCategories() {
        val server = CommunityModelMapper.server(fixture.server)
        assertEquals("server", server.id)
        assertEquals("file", server.icon?.id)
        assertEquals("banner", server.banner?.id)
        assertEquals(listOf("channel"), server.channelIds)
        assertEquals("Markets", server.categories.single().title)
        assertEquals("Trader", server.roles.getValue("role").name)
        assertEquals(emptyList(), CommunityModelMapper.server(fixture.server.copy(categories = null)).categories)

        val channel = CommunityModelMapper.channel(fixture.channel)
        assertEquals("server", channel.serverId)
        assertEquals(7, channel.defaultPermissions?.allow)
        assertEquals(2, channel.rolePermissions.getValue("role").deny)
        assertEquals(5, channel.slowmodeSeconds)

        val user = CommunityModelMapper.user(fixture.user)
        assertEquals("Ada Lovelace", user.displayName)
        assertEquals("coding", user.status?.text)
        assertEquals("bot-owner", user.botOwnerId)
        assertNull(CommunityModelMapper.user(fixture.user.copy(bot = Json.parseToJsonElement("[]"))).botOwnerId)

        val member = CommunityModelMapper.member(fixture.member)
        assertEquals("server", member.id.serverId)
        assertEquals("user", member.id.userId)
        assertEquals("Countess", member.nickname)
        assertEquals(fixture.category.id, CommunityModelMapper.category(fixture.category).id)
        assertEquals(PermissionOverride(7, 2), CommunityModelMapper.permissions(fixture.permission))
        assertEquals("image/png", CommunityModelMapper.file(fixture.file).contentType)
        assertEquals("role", CommunityModelMapper.role("role", fixture.role).id)
    }

    @Test
    fun preservesMemberUserPairingAndRejectsMissingPairs() {
        val directory =
            CommunityModelMapper.memberDirectory(MemberDirectoryDto(listOf(fixture.user), listOf(fixture.member)))
        assertEquals("user", directory.entries.single().user.id)
        assertEquals("user", directory.entries.single().member.id.userId)

        assertFailsWith<IllegalArgumentException> {
            CommunityModelMapper.memberDirectory(MemberDirectoryDto(emptyList(), listOf(fixture.member)))
        }
    }

    @Test
    fun mapsInviteAliasesOptionalServerFieldsAndRequiredGroupFields() {
        val json = Json { ignoreUnknownKeys = true }
        val aliased = json.decodeFromString<InvitePreviewDto>(
            """{"code":"alias","server":"server","serverName":"Stonks","memberCount":3}""",
        )
        val server = assertIs<ResolvedInvite.Server>(CommunityModelMapper.resolvedInvite(aliased, "requested"))
        assertEquals("alias", server.code)
        assertEquals(3, server.memberCount)
        assertNull(server.serverIcon)
        assertNull(server.channelId)

        val minimalServer = assertIs<ResolvedInvite.Server>(
            CommunityModelMapper.resolvedInvite(
                InvitePreviewDto(serverId = "server", serverName = "Stonks"),
                "fallback"
            ),
        )
        assertEquals("fallback", minimalServer.code)
        assertEquals(0, minimalServer.memberCount)

        val group = assertIs<ResolvedInvite.Group>(
            CommunityModelMapper.resolvedInvite(
                InvitePreviewDto(channelId = "group", channelName = "Group", userName = "Ada"),
                "group-code",
            ),
        )
        assertEquals("Ada", group.creatorName)
        listOf(
            InvitePreviewDto(channelName = "Group", userName = "Ada"),
            InvitePreviewDto(channelId = "group", userName = "Ada"),
            InvitePreviewDto(channelId = "group", channelName = "Group"),
        ).forEach { assertFailsWith<IllegalArgumentException> { CommunityModelMapper.resolvedInvite(it, "code") } }

        val invite = json.decodeFromString<InviteDto>(
            """{"code":"alias","server_id":"server","channelId":"channel","creator_id":"user","maximumUses":4,"expiresAt":"later"}""",
        )
        assertEquals("alias", CommunityModelMapper.invite(invite).code)
        assertEquals(4, CommunityModelMapper.invite(invite).maximumUses)
    }

    @Test
    fun mapsJoinListWrappersAndBothCreatedRoleForms() {
        val joined = CommunityModelMapper.joinedInvite(JoinedInviteDto(fixture.server, listOf(fixture.channel)))
        assertEquals("server", joined.server.id)
        assertEquals("channel", joined.channels.single().id)

        assertEquals(
            listOf("invite"),
            CommunityModelMapper.invites(InviteListDto(listOf(fixture.invite))).map { it.code })
        assertEquals(listOf("invite"), CommunityModelMapper.invites(listOf(fixture.invite)).map { it.code })

        val flat = CommunityModelMapper.createdRole(
            CreatedRoleDto(id = "flat", name = "Flat", permissions = PermissionOverrideDto(1, 2)),
        )
        assertEquals("flat", flat.roleId)
        assertEquals("Flat", flat.role.name)
        val nested = CommunityModelMapper.createdRole(
            CreatedRoleDto(role = CreatedRoleValueDto("nested", "Nested", permissions = PermissionOverrideDto(3, 4))),
        )
        assertEquals("nested", nested.roleId)
        assertEquals(4, nested.role.permissions.deny)
        assertFailsWith<IllegalStateException> { CommunityModelMapper.createdRole(CreatedRoleDto(name = "missing id")) }
        assertFailsWith<IllegalArgumentException> { CommunityModelMapper.createdRole(CreatedRoleDto(id = "missing-role")) }
    }
}

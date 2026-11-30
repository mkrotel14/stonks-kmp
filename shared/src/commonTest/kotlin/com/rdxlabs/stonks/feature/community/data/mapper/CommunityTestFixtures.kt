package com.rdxlabs.stonks.feature.community.data.mapper

import com.rdxlabs.stonks.feature.community.data.dto.CategoryDto
import com.rdxlabs.stonks.feature.community.data.dto.ChannelDto
import com.rdxlabs.stonks.feature.community.data.dto.FileReferenceDto
import com.rdxlabs.stonks.feature.community.data.dto.InviteDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberIdDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionOverrideDto
import com.rdxlabs.stonks.feature.community.data.dto.RoleDto
import com.rdxlabs.stonks.feature.community.data.dto.ServerDto
import com.rdxlabs.stonks.feature.community.data.dto.UserDto
import com.rdxlabs.stonks.feature.community.data.dto.UserStatusDto
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object CommunityTestFixtures {
    val file = FileReferenceDto("file", "avatars", "image/png")
    val permission = PermissionOverrideDto(a = 7, d = 2)
    val role = RoleDto("Trader", 3, "#00ff00", true, file, permission)
    val category = CategoryDto("cat", "Markets", listOf("channel"))
    val server = ServerDto(
        id = "server",
        name = "Stonks",
        description = "Community",
        icon = file,
        banner = file.copy(id = "banner", tag = "banners"),
        owner = "user",
        channels = listOf("channel"),
        categories = listOf(category),
        defaultPermissions = 42,
        roles = mapOf("role" to role),
    )
    val channel = ChannelDto(
        id = "channel",
        type = "TextChannel",
        name = "general",
        description = "Chat",
        server = "server",
        recipients = listOf("user"),
        lastMessageId = "message",
        owner = "user",
        permissions = 9,
        defaultPermissions = permission,
        rolePermissions = mapOf("role" to permission),
        slowmode = 5,
        nsfw = true,
    )
    val user = UserDto(
        id = "user",
        username = "Ada",
        discriminator = "0001",
        displayName = "Ada Lovelace",
        pronouns = "she/her",
        avatar = file,
        status = UserStatusDto("coding", "Online"),
        online = true,
        privileged = true,
        relationship = "Friend",
        bot = buildJsonObject { put("owner", "bot-owner") },
    )
    val member = MemberDto(
        id = MemberIdDto("server", "user"),
        nickname = "Countess",
        pronouns = "she/her",
        avatar = file,
        roles = listOf("role"),
        timeout = "2027-01-01T00:00:00Z",
        joinedAt = "2026-01-01T00:00:00Z",
    )
    val invite = InviteDto("invite", "server", "channel", "user", 10, 2, "2027-01-01T00:00:00Z")

    const val serverJson = """{"_id":"server","name":"Stonks","owner":"user"}"""
    const val channelJson = """{"_id":"channel","channel_type":"TextChannel","name":"general"}"""
    const val roleJson = """{"name":"Trader","permissions":{"a":7,"d":2}}"""
    const val createdRoleJson = """{"_id":"role","name":"Trader","permissions":{"a":7,"d":2}}"""
    const val inviteJson =
        """{"_id":"invite","server":"server","channel":"channel","creator":"user","max_uses":10,"uses":2}"""
    const val previewJson = """{"_id":"invite","server_id":"server","server_name":"Stonks"}"""
    const val directoryJson = """{"users":[],"members":[]}"""
    const val joinedServerJson =
        """{"server":{"_id":"server","name":"Stonks","owner":"user"},"channels":[]}"""
    const val joinedGroupJson =
        """{"channel":{"_id":"channel","channel_type":"Group","name":"Group"},"users":[{"_id":"user","username":"Ada"}]}"""
}

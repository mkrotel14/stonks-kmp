package com.rdxlabs.stonks.feature.community.data.mapper

import com.rdxlabs.stonks.feature.community.data.dto.BanMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateInviteRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.DefaultServerPermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionValueDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateServerRequestDto
import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelKind
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest

internal object CommunityRequestMapper {
    fun createChannel(request: ChannelCreateRequest): CreateChannelRequestDto = CreateChannelRequestDto(
        type = when (request.kind) {
            ChannelKind.TEXT -> "Text"
            ChannelKind.VOICE -> "Voice"
        },
        name = request.name,
        description = request.description,
        nsfw = request.nsfw,
    )

    fun updateChannel(request: ChannelUpdateRequest): UpdateChannelRequestDto = UpdateChannelRequestDto(
        name = requiredValue(request.name, "Channel name"),
        description = request.description.valueOrNull(),
        icon = request.iconFileId.valueOrNull(),
        slowmode = request.slowmodeSeconds.valueOrNull(),
        nsfw = request.nsfw.valueOrDefaultOnClear(false),
        remove = buildList {
            request.description.addRemoval(this, "Description")
            request.iconFileId.addRemoval(this, "Icon")
            request.slowmodeSeconds.addRemoval(this, "Slowmode")
        },
    )

    fun updateServer(request: ServerUpdateRequest): UpdateServerRequestDto = UpdateServerRequestDto(
        name = requiredValue(request.name, "Server name"),
        description = request.description.valueOrNull(),
        icon = request.iconFileId.valueOrNull(),
        banner = request.bannerFileId.valueOrNull(),
        owner = requiredValue(request.ownerId, "Server owner"),
        discoverable = request.discoverable.valueOrDefaultOnClear(false),
        analytics = request.analyticsEnabled.valueOrDefaultOnClear(false),
        remove = buildList {
            request.description.addRemoval(this, "Description")
            request.iconFileId.addRemoval(this, "Icon")
            request.bannerFileId.addRemoval(this, "Banner")
        },
    )

    fun createRole(request: RoleCreateRequest): CreateRoleRequestDto = CreateRoleRequestDto(request.name)

    fun updateRole(request: RoleUpdateRequest): UpdateRoleRequestDto = UpdateRoleRequestDto(
        name = requiredValue(request.name, "Role name"),
        colour = request.colour.valueOrNull(),
        hoist = request.hoist.valueOrDefaultOnClear(false),
        icon = request.iconFileId.valueOrNull(),
        remove = buildList {
            request.colour.addRemoval(this, "Colour")
            request.iconFileId.addRemoval(this, "Icon")
        },
    )

    fun editMember(request: MemberEditRequest): UpdateMemberRequestDto = UpdateMemberRequestDto(
        nickname = request.nickname.valueOrNull(),
        pronouns = request.pronouns.valueOrNull(),
        avatar = request.avatarFileId.valueOrNull(),
        roles = request.roleIds.valueOrNull(),
        timeout = request.timeoutUntil.valueOrNull(),
        canPublish = request.canPublish.valueOrNull(),
        canReceive = request.canReceive.valueOrNull(),
        voiceChannel = request.voiceChannelId.valueOrNull(),
        remove = buildList {
            request.nickname.addRemoval(this, "Nickname")
            request.pronouns.addRemoval(this, "Pronouns")
            request.avatarFileId.addRemoval(this, "Avatar")
            request.roleIds.addRemoval(this, "Roles")
            request.timeoutUntil.addRemoval(this, "Timeout")
            request.canPublish.addRemoval(this, "CanPublish")
            request.canReceive.addRemoval(this, "CanReceive")
            request.voiceChannelId.addRemoval(this, "VoiceChannel")
        },
    )

    fun banMember(request: BanMemberRequest): BanMemberRequestDto = BanMemberRequestDto(
        reason = request.reason,
        deleteMessageSeconds = request.deleteMessageSeconds,
    )

    fun createInvite(request: CreateInviteRequest): CreateInviteRequestDto = CreateInviteRequestDto(
        maximumUses = request.maximumUses,
        expires = request.expiresAt,
    )

    fun rolePermissions(request: SetRolePermissionsRequest): PermissionRequestDto = PermissionRequestDto(
        permissions = PermissionValueDto(
            allow = request.permissions.allow,
            deny = request.permissions.deny,
        ),
    )

    fun defaultServerPermissions(permissions: Long): DefaultServerPermissionRequestDto =
        DefaultServerPermissionRequestDto(permissions)

    private fun <T> FieldUpdate<T>.valueOrNull(): T? = when (this) {
        FieldUpdate.Unchanged, FieldUpdate.Clear -> null
        is FieldUpdate.Set -> value
    }

    private fun <T> FieldUpdate<T>.valueOrDefaultOnClear(default: T): T? = when (this) {
        FieldUpdate.Unchanged -> null
        FieldUpdate.Clear -> default
        is FieldUpdate.Set -> value
    }

    private fun <T> requiredValue(update: FieldUpdate<T>, label: String): T? = when (update) {
        FieldUpdate.Unchanged -> null
        FieldUpdate.Clear -> throw IllegalArgumentException("$label cannot be cleared")
        is FieldUpdate.Set -> update.value
    }

    private fun FieldUpdate<*>.addRemoval(target: MutableList<String>, field: String) {
        if (this === FieldUpdate.Clear) target += field
    }
}

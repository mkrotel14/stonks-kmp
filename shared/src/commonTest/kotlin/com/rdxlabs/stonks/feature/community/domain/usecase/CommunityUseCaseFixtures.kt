package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.feature.community.domain.model.*
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints
import com.rdxlabs.stonks.feature.gateway.domain.model.*
import com.rdxlabs.stonks.feature.permission.domain.model.Permission

internal object CommunityUseCaseFixtures {
    const val SERVER_ID = "server1"
    const val CHANNEL_ID = "channel1"
    const val ACTOR_ID = "actor1"
    const val TARGET_ID = "target1"
    const val OWNER_ID = "owner1"
    const val ACTOR_ROLE = "actorrole"
    const val TARGET_ROLE = "targetrole"
    const val CODE = "invite-code"

    val deployment = Deployment(
        "https://example.test", "Test", false, "0.8",
        DeploymentCapabilities(false, false, CaptchaConfiguration(false, null), 1000),
        DeploymentEndpoints("https://example.test/api", "wss://example.test", null, null, null, false),
    )
    val user = User(ACTOR_ID, "actor", null, null, null, null, null, true, false, null, null)
    val targetUser = User(TARGET_ID, "target", null, null, null, null, null, true, false, null, null)
    val actorRole = Role(ACTOR_ROLE, "Actor", 1, null, false, null, PermissionOverride(0, 0))
    val targetRole = Role(TARGET_ROLE, "Target", 10, null, false, null, PermissionOverride(0, 0))
    val serverUpdate = ServerUpdateRequest(name = FieldUpdate.Set("Renamed"))
    val channelCreate = ChannelCreateRequest(ChannelKind.TEXT, "general")
    val channelUpdate = ChannelUpdateRequest(name = FieldUpdate.Set("renamed"))
    val categories = CategoryReplacementRequest(listOf(Category("category1", "General", listOf(CHANNEL_ID))))
    val roleCreate = RoleCreateRequest("Role")
    val roleUpdate = RoleUpdateRequest(name = FieldUpdate.Set("Renamed"))
    val rolePermissions = SetRolePermissionsRequest(TARGET_ROLE, PermissionOverride(1, 0))
    val defaultPermissions = SetDefaultPermissionsRequest(1)
    val memberEdit = MemberEditRequest(nickname = FieldUpdate.Set("Nick"))
    val ban = BanMemberRequest("reason", 0)
    val inviteRequest = CreateInviteRequest(3, null)

    fun snapshot(
        vararg permissions: Permission,
        includeTarget: Boolean = true,
        ownerId: String = OWNER_ID
    ): GatewaySnapshot {
        val bits = permissions.fold(0L) { value, permission -> value or permission.mask }
        val server = Server(
            SERVER_ID, "Server", null, null, null, ownerId, listOf(CHANNEL_ID), emptyList(), bits,
            mapOf(ACTOR_ROLE to actorRole, TARGET_ROLE to targetRole),
        )
        val channel = Channel(
            CHANNEL_ID, "TextChannel", "general", null, SERVER_ID, emptyList(), null, null, null,
            PermissionOverride(Permission.VIEW_CHANNEL.mask, 0), emptyMap(), null, false,
        )
        val members = buildMap {
            put(
                MemberId(SERVER_ID, ACTOR_ID),
                Member(MemberId(SERVER_ID, ACTOR_ID), null, null, null, listOf(ACTOR_ROLE), null, null)
            )
            if (includeTarget) put(
                MemberId(SERVER_ID, TARGET_ID),
                Member(MemberId(SERVER_ID, TARGET_ID), null, null, null, listOf(TARGET_ROLE), null, null)
            )
            put(
                MemberId(SERVER_ID, OWNER_ID),
                Member(MemberId(SERVER_ID, OWNER_ID), null, null, null, emptyList(), null, null)
            )
        }
        return GatewaySnapshot(
            user,
            mapOf(TARGET_ID to targetUser),
            mapOf(SERVER_ID to server),
            mapOf(CHANNEL_ID to channel),
            members,
            emptyMap(),
            emptyMap()
        )
    }
}

package com.rdxlabs.stonks.feature.community.domain.service

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CommunityAuthorizationPolicyTest {
    private val policy = CommunityAuthorizationPolicy()

    @Test
    fun authenticatedMemberRequiresResolvableServerMembership() {
        assertNull(policy.requireAuthenticatedMember(snapshot(), SERVER_ID))
        assertError(
            policy.requireAuthenticatedMember(snapshot(members = emptyMap()), SERVER_ID),
            AppErrorCode.NOT_FOUND
        )
        assertError(
            policy.requireAuthenticatedMember(snapshot(servers = emptyMap()), SERVER_ID),
            AppErrorCode.NOT_FOUND
        )
    }

    @Test
    fun serverPermissionGateRequiresEveryPermission() {
        val allowed = snapshot(permissions = setOf(Permission.MANAGE_SERVER, Permission.BAN_MEMBERS))

        assertNull(policy.requireServerPermissions(allowed, SERVER_ID))
        assertNull(
            policy.requireServerPermissions(
                allowed,
                SERVER_ID,
                Permission.MANAGE_SERVER,
                Permission.BAN_MEMBERS
            )
        )
        assertError(
            policy.requireServerPermissions(allowed, SERVER_ID, Permission.MANAGE_SERVER, Permission.KICK_MEMBERS),
            AppErrorCode.UNAUTHORIZED,
        )
    }

    @Test
    fun channelPermissionGateAllowsGrantedAndFailsDeniedOrUnavailable() {
        val allowed = snapshot(permissions = setOf(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE))

        assertNull(
            policy.requireChannelPermissions(
                allowed,
                CHANNEL_ID,
                Permission.VIEW_CHANNEL,
                Permission.SEND_MESSAGE
            )
        )
        assertError(policy.requireChannelPermissions(allowed, CHANNEL_ID, Permission.REACT), AppErrorCode.UNAUTHORIZED)
        assertError(
            policy.requireChannelPermissions(allowed.copy(channels = emptyMap()), "missing", Permission.VIEW_CHANNEL),
            AppErrorCode.NOT_FOUND,
        )
    }

    @Test
    fun roleActionRequiresPermissionExistingRoleAndStrictlyLowerRank() {
        val configured = hierarchySnapshot(permissions = setOf(Permission.MANAGE_ROLE))

        assertNull(policy.requireRoleAction(configured, SERVER_ID, LOWER_ROLE, Permission.MANAGE_ROLE))
        assertError(
            policy.requireRoleAction(configured, SERVER_ID, EQUAL_ROLE, Permission.MANAGE_ROLE),
            AppErrorCode.UNAUTHORIZED
        )
        assertError(
            policy.requireRoleAction(configured, SERVER_ID, HIGHER_ROLE, Permission.MANAGE_ROLE),
            AppErrorCode.UNAUTHORIZED
        )
        assertError(
            policy.requireRoleAction(configured, SERVER_ID, "missing", Permission.MANAGE_ROLE),
            AppErrorCode.NOT_FOUND
        )
        assertError(
            policy.requireRoleAction(hierarchySnapshot(), SERVER_ID, LOWER_ROLE, Permission.MANAGE_ROLE),
            AppErrorCode.UNAUTHORIZED,
        )
    }

    @Test
    fun roleActionFailsClosedForMissingActorAndNullOrUnknownActorRoles() {
        val base = hierarchySnapshot(permissions = setOf(Permission.MANAGE_ROLE))
        val server = base.servers.getValue(SERVER_ID)

        assertError(
            policy.requireRoleAction(
                base.copy(members = base.members - MemberId(SERVER_ID, ACTOR)),
                SERVER_ID,
                LOWER_ROLE,
                Permission.MANAGE_ROLE
            ),
            AppErrorCode.NOT_FOUND,
        )
        assertError(
            policy.requireRoleAction(
                base.withActorRoles(listOf("unknown")),
                SERVER_ID,
                LOWER_ROLE,
                Permission.MANAGE_ROLE
            ),
            AppErrorCode.UNAUTHORIZED,
        )
        val nullRole = role("nullRank", null)
        val nullRankSnapshot =
            base.copy(servers = mapOf(SERVER_ID to server.copy(roles = server.roles + (nullRole.id to nullRole))))
                .withActorRoles(listOf(nullRole.id))
        assertError(
            policy.requireRoleAction(nullRankSnapshot, SERVER_ID, LOWER_ROLE, Permission.MANAGE_ROLE),
            AppErrorCode.UNAUTHORIZED
        )
    }

    @Test
    fun memberActionEnforcesPermissionSelfAndOwnerSafeguards() {
        val configured = hierarchySnapshot(permissions = setOf(Permission.KICK_MEMBERS))

        assertNull(policy.requireMemberAction(configured, SERVER_ID, TARGET, Permission.KICK_MEMBERS))
        assertNull(policy.requireMemberAction(configured, SERVER_ID, ACTOR, Permission.KICK_MEMBERS))
        assertError(
            policy.requireMemberAction(configured, SERVER_ID, ACTOR, Permission.KICK_MEMBERS, prohibitSelf = true),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberAction(configured, SERVER_ID, OWNER, Permission.KICK_MEMBERS),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberAction(configured, SERVER_ID, "missing", Permission.KICK_MEMBERS),
            AppErrorCode.NOT_FOUND
        )
        assertError(
            policy.requireMemberAction(hierarchySnapshot(), SERVER_ID, TARGET, Permission.KICK_MEMBERS),
            AppErrorCode.UNAUTHORIZED,
        )
    }

    @Test
    fun memberActionRequiresTargetStrictlyBelowActorAndKnownRank() {
        val base = hierarchySnapshot(permissions = setOf(Permission.BAN_MEMBERS))

        assertError(
            policy.requireMemberAction(
                base.withMemberRoles(TARGET, listOf(EQUAL_ROLE)),
                SERVER_ID,
                TARGET,
                Permission.BAN_MEMBERS
            ),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberAction(
                base.withMemberRoles(TARGET, listOf(HIGHER_ROLE)),
                SERVER_ID,
                TARGET,
                Permission.BAN_MEMBERS
            ),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberAction(
                base.withMemberRoles(TARGET, listOf("unknown")),
                SERVER_ID,
                TARGET,
                Permission.BAN_MEMBERS
            ),
            AppErrorCode.NOT_FOUND,
        )
        val server = base.servers.getValue(SERVER_ID)
        val nullRole = role("nullRank", null)
        val nullTarget =
            base.copy(servers = mapOf(SERVER_ID to server.copy(roles = server.roles + (nullRole.id to nullRole))))
                .withMemberRoles(TARGET, listOf(nullRole.id))
        assertError(
            policy.requireMemberAction(nullTarget, SERVER_ID, TARGET, Permission.BAN_MEMBERS),
            AppErrorCode.NOT_FOUND
        )
    }

    @Test
    fun memberEditRequiresPermissionSelectedByEachChangedField() {
        val cases = listOf(
            MemberEditRequest(nickname = FieldUpdate.Set("nick")) to Permission.MANAGE_NICKNAMES,
            MemberEditRequest(pronouns = FieldUpdate.Clear) to Permission.MANAGE_NICKNAMES,
            MemberEditRequest(avatarFileId = FieldUpdate.Clear) to Permission.REMOVE_AVATARS,
            MemberEditRequest(roleIds = FieldUpdate.Clear) to Permission.ASSIGN_ROLES,
            MemberEditRequest(timeoutUntil = FieldUpdate.Clear) to Permission.TIMEOUT_MEMBERS,
            MemberEditRequest(canPublish = FieldUpdate.Set(false)) to Permission.MUTE_MEMBERS,
            MemberEditRequest(canReceive = FieldUpdate.Set(false)) to Permission.DEAFEN_MEMBERS,
            MemberEditRequest(voiceChannelId = FieldUpdate.Clear) to Permission.MOVE_MEMBERS,
        )

        cases.forEach { (request, permission) ->
            assertNull(
                policy.requireMemberEdit(
                    hierarchySnapshot(permissions = setOf(permission)),
                    SERVER_ID,
                    TARGET,
                    request
                ),
                permission.name,
            )
            assertError(
                policy.requireMemberEdit(hierarchySnapshot(), SERVER_ID, TARGET, request),
                AppErrorCode.UNAUTHORIZED,
                permission.name,
            )
        }
    }

    @Test
    fun selfMemberEditUsesSelfPermissionsAndDoesNotApplyTargetHierarchy() {
        val nickname = MemberEditRequest(nickname = FieldUpdate.Set("self"))
        val avatar = MemberEditRequest(avatarFileId = FieldUpdate.Set("avatar1"))

        assertNull(
            policy.requireMemberEdit(hierarchySnapshot(setOf(Permission.CHANGE_NICKNAME)), SERVER_ID, ACTOR, nickname),
        )
        assertError(
            policy.requireMemberEdit(hierarchySnapshot(setOf(Permission.MANAGE_NICKNAMES)), SERVER_ID, ACTOR, nickname),
            AppErrorCode.UNAUTHORIZED,
        )
        assertNull(
            policy.requireMemberEdit(hierarchySnapshot(setOf(Permission.CHANGE_AVATAR)), SERVER_ID, ACTOR, avatar),
        )
        assertNull(
            policy.requireMemberEdit(
                hierarchySnapshot(setOf(Permission.CHANGE_AVATAR)),
                SERVER_ID,
                ACTOR,
                MemberEditRequest(avatarFileId = FieldUpdate.Clear),
            ),
        )
    }

    @Test
    fun editingAnotherMembersAvatarCanOnlyClearIt() {
        assertNull(
            policy.requireMemberEdit(
                hierarchySnapshot(setOf(Permission.REMOVE_AVATARS)),
                SERVER_ID,
                TARGET,
                MemberEditRequest(avatarFileId = FieldUpdate.Clear),
            ),
        )
        assertError(
            policy.requireMemberEdit(
                hierarchySnapshot(setOf(Permission.REMOVE_AVATARS, Permission.CHANGE_AVATAR)),
                SERVER_ID,
                TARGET,
                MemberEditRequest(avatarFileId = FieldUpdate.Set("avatar1")),
            ),
            AppErrorCode.UNAUTHORIZED,
        )
    }

    @Test
    fun emptyMemberEditNeedsMembershipButNoPermissionOrHierarchy() {
        val equalRankTarget = hierarchySnapshot().withMemberRoles(TARGET, listOf(EQUAL_ROLE))

        assertNull(policy.requireMemberEdit(equalRankTarget, SERVER_ID, TARGET, MemberEditRequest()))
        assertError(
            policy.requireMemberEdit(
                equalRankTarget.copy(
                    members = equalRankTarget.members - MemberId(
                        SERVER_ID,
                        TARGET
                    )
                ), SERVER_ID, TARGET, MemberEditRequest()
            ),
            AppErrorCode.NOT_FOUND,
        )
    }

    @Test
    fun memberEditProtectsOwnerAndEnforcesTargetHierarchyForChanges() {
        val permitted = hierarchySnapshot(setOf(Permission.MANAGE_NICKNAMES))
        val request = MemberEditRequest(nickname = FieldUpdate.Clear)

        assertError(policy.requireMemberEdit(permitted, SERVER_ID, OWNER, request), AppErrorCode.UNAUTHORIZED)
        assertError(
            policy.requireMemberEdit(permitted.withMemberRoles(TARGET, listOf(EQUAL_ROLE)), SERVER_ID, TARGET, request),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberEdit(permitted.withMemberRoles(TARGET, listOf("unknown")), SERVER_ID, TARGET, request),
            AppErrorCode.NOT_FOUND,
        )
    }

    @Test
    fun assigningRolesRequiresEverySetRoleToExistHaveRankAndBeBelowActor() {
        val permitted = hierarchySnapshot(setOf(Permission.ASSIGN_ROLES))

        assertNull(
            policy.requireMemberEdit(
                permitted,
                SERVER_ID,
                TARGET,
                MemberEditRequest(roleIds = FieldUpdate.Set(listOf(LOWER_ROLE)))
            ),
        )
        assertNull(
            policy.requireMemberEdit(
                permitted,
                SERVER_ID,
                TARGET,
                MemberEditRequest(roleIds = FieldUpdate.Set(emptyList()))
            ),
        )
        assertNull(
            policy.requireMemberEdit(permitted, SERVER_ID, TARGET, MemberEditRequest(roleIds = FieldUpdate.Clear)),
        )
        assertError(
            policy.requireMemberEdit(
                permitted,
                SERVER_ID,
                TARGET,
                MemberEditRequest(roleIds = FieldUpdate.Set(listOf(EQUAL_ROLE)))
            ),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberEdit(
                permitted,
                SERVER_ID,
                TARGET,
                MemberEditRequest(roleIds = FieldUpdate.Set(listOf("unknown")))
            ),
            AppErrorCode.NOT_FOUND,
        )
        val server = permitted.servers.getValue(SERVER_ID)
        val nullRole = role("nullRank", null)
        val nullRank =
            permitted.copy(servers = mapOf(SERVER_ID to server.copy(roles = server.roles + (nullRole.id to nullRole))))
        assertError(
            policy.requireMemberEdit(
                nullRank,
                SERVER_ID,
                TARGET,
                MemberEditRequest(roleIds = FieldUpdate.Set(listOf(nullRole.id)))
            ),
            AppErrorCode.NOT_FOUND,
        )
    }

    @Test
    fun ordinaryMemberCannotAssignRolesToSelfEvenWithPermission() {
        assertError(
            policy.requireMemberEdit(
                hierarchySnapshot(setOf(Permission.ASSIGN_ROLES)),
                SERVER_ID,
                ACTOR,
                MemberEditRequest(roleIds = FieldUpdate.Set(listOf(LOWER_ROLE))),
            ),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberEdit(
                hierarchySnapshot(setOf(Permission.ASSIGN_ROLES)),
                SERVER_ID,
                ACTOR,
                MemberEditRequest(roleIds = FieldUpdate.Clear),
            ),
            AppErrorCode.UNAUTHORIZED,
        )
    }

    @Test
    fun ownerAndPrivilegedActorBypassPermissionsAndHierarchy() {
        listOf(
            hierarchySnapshot(currentUser = user(OWNER), permissions = emptySet(), includeActorMember = false),
            hierarchySnapshot(
                currentUser = user(ACTOR, privileged = true),
                permissions = emptySet(),
                includeActorMember = false
            ),
        ).forEach { bypassing ->
            assertNull(policy.requireServerPermissions(bypassing, SERVER_ID, Permission.MANAGE_SERVER))
            assertNull(policy.requireRoleAction(bypassing, SERVER_ID, HIGHER_ROLE, Permission.MANAGE_ROLE))
            assertNull(policy.requireMemberAction(bypassing, SERVER_ID, TARGET, Permission.BAN_MEMBERS))
            assertNull(
                policy.requireMemberEdit(
                    bypassing,
                    SERVER_ID,
                    TARGET,
                    MemberEditRequest(roleIds = FieldUpdate.Set(listOf(HIGHER_ROLE))),
                ),
            )
        }
    }

    @Test
    fun bypassDoesNotPermitProhibitedSelfOrEditingAnotherOwnersMemberRecord() {
        val privileged = hierarchySnapshot(currentUser = user(ACTOR, privileged = true), includeActorMember = false)

        assertError(
            policy.requireMemberAction(privileged, SERVER_ID, ACTOR, Permission.KICK_MEMBERS, prohibitSelf = true),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberAction(privileged, SERVER_ID, OWNER, Permission.KICK_MEMBERS),
            AppErrorCode.UNAUTHORIZED,
        )
        assertError(
            policy.requireMemberEdit(privileged, SERVER_ID, OWNER, MemberEditRequest(nickname = FieldUpdate.Clear)),
            AppErrorCode.UNAUTHORIZED,
        )
    }

    private fun hierarchySnapshot(
        permissions: Set<Permission> = emptySet(),
        currentUser: User = user(ACTOR),
        includeActorMember: Boolean = true,
    ): GatewaySnapshot {
        val roles = mapOf(
            ACTOR_ROLE to role(ACTOR_ROLE, 10),
            HIGHER_ROLE to role(HIGHER_ROLE, 5),
            EQUAL_ROLE to role(EQUAL_ROLE, 10),
            LOWER_ROLE to role(LOWER_ROLE, 20),
        )
        val server = server(ownerId = OWNER, permissions = permissions, roles = roles)
        val members = buildMap {
            if (includeActorMember) put(MemberId(SERVER_ID, currentUser.id), member(currentUser.id, listOf(ACTOR_ROLE)))
            put(MemberId(SERVER_ID, TARGET), member(TARGET, listOf(LOWER_ROLE)))
            put(MemberId(SERVER_ID, OWNER), member(OWNER, listOf(HIGHER_ROLE)))
        }
        return snapshot(currentUser, server, members)
    }

    private fun snapshot(
        currentUser: User = user(ACTOR),
        server: Server = server(),
        members: Map<MemberId, Member> = mapOf(MemberId(SERVER_ID, currentUser.id) to member(currentUser.id)),
        servers: Map<String, Server> = mapOf(server.id to server),
        channels: Map<String, Channel> = mapOf(CHANNEL_ID to channel()),
        permissions: Set<Permission>? = null,
    ): GatewaySnapshot {
        val configuredServer = permissions?.let { server.copy(defaultPermissions = bits(it)) } ?: server
        return GatewaySnapshot(
            currentUser = currentUser,
            users = emptyMap(),
            servers = if (servers.keys == setOf(server.id)) mapOf(server.id to configuredServer) else servers,
            channels = channels,
            members = members,
            unreads = emptyMap(),
            voiceStates = emptyMap(),
        )
    }

    private fun snapshot(currentUser: User, server: Server, members: Map<MemberId, Member>): GatewaySnapshot =
        GatewaySnapshot(
            currentUser = currentUser,
            users = emptyMap(),
            servers = mapOf(server.id to server),
            channels = mapOf(CHANNEL_ID to channel()),
            members = members,
            unreads = emptyMap(),
            voiceStates = emptyMap(),
        )

    private fun GatewaySnapshot.withActorRoles(roleIds: List<String>): GatewaySnapshot = withMemberRoles(ACTOR, roleIds)

    private fun GatewaySnapshot.withMemberRoles(userId: String, roleIds: List<String>): GatewaySnapshot {
        val id = MemberId(SERVER_ID, userId)
        return copy(members = members + (id to members.getValue(id).copy(roleIds = roleIds)))
    }

    private fun user(id: String, privileged: Boolean = false): User = User(
        id = id,
        username = id,
        discriminator = null,
        displayName = null,
        pronouns = null,
        avatar = null,
        status = null,
        online = true,
        privileged = privileged,
        relationship = null,
        botOwnerId = null,
    )

    private fun server(
        ownerId: String = OWNER,
        permissions: Set<Permission> = setOf(Permission.VIEW_CHANNEL),
        roles: Map<String, Role> = emptyMap(),
    ): Server = Server(
        id = SERVER_ID,
        name = "Server",
        description = null,
        icon = null,
        banner = null,
        ownerId = ownerId,
        channelIds = listOf(CHANNEL_ID),
        categories = emptyList(),
        defaultPermissions = bits(permissions),
        roles = roles,
    )

    private fun channel(): Channel = Channel(
        id = CHANNEL_ID,
        type = "TextChannel",
        name = "Channel",
        description = null,
        serverId = SERVER_ID,
        recipientIds = emptyList(),
        lastMessageId = null,
        ownerId = null,
        permissions = null,
        defaultPermissions = null,
        rolePermissions = emptyMap(),
        slowmodeSeconds = null,
        nsfw = false,
    )

    private fun member(userId: String, roleIds: List<String> = emptyList()): Member = Member(
        id = MemberId(SERVER_ID, userId),
        nickname = null,
        pronouns = null,
        avatar = null,
        roleIds = roleIds,
        timeout = null,
        joinedAt = null,
    )

    private fun role(id: String, rank: Long?): Role = Role(
        id = id,
        name = id,
        rank = rank,
        colour = null,
        hoist = false,
        icon = null,
        permissions = PermissionOverride(0, 0),
    )

    private fun bits(permissions: Set<Permission>): Long =
        permissions.fold(0L) { bits, permission -> bits or permission.mask }

    private fun assertError(error: AppError?, code: AppErrorCode, context: String = "") {
        assertEquals(code, assertNotNull(error, context).code, context)
    }

    private companion object {
        const val SERVER_ID = "server"
        const val CHANNEL_ID = "channel"
        const val ACTOR = "actor"
        const val TARGET = "target"
        const val OWNER = "owner"
        const val ACTOR_ROLE = "actorRole"
        const val HIGHER_ROLE = "higherRole"
        const val EQUAL_ROLE = "equalRole"
        const val LOWER_ROLE = "lowerRole"
    }
}

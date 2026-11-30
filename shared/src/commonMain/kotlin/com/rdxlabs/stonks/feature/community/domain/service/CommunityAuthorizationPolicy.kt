package com.rdxlabs.stonks.feature.community.domain.service

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine

public class CommunityAuthorizationPolicy(
    private val permissionEngine: PermissionEngine = PermissionEngine(),
) {
    public fun requireAuthenticatedMember(
        snapshot: GatewaySnapshot,
        serverId: String,
    ): AppError? = requireServerPermissions(snapshot, serverId)

    public fun requireServerPermissions(
        snapshot: GatewaySnapshot,
        serverId: String,
        vararg required: Permission,
    ): AppError? = when (val evaluation = permissionEngine.evaluateServer(snapshot, serverId)) {
        is PermissionEvaluation.Available -> if (evaluation.permissions.allowsAll(*required)) null else unauthorized()
        is PermissionEvaluation.Unavailable -> unavailable()
    }

    public fun requireChannelPermissions(
        snapshot: GatewaySnapshot,
        channelId: String,
        vararg required: Permission,
    ): AppError? = when (val evaluation = permissionEngine.evaluateChannel(snapshot, channelId)) {
        is PermissionEvaluation.Available -> if (evaluation.permissions.allowsAll(*required)) null else unauthorized()
        is PermissionEvaluation.Unavailable -> unavailable()
    }

    public fun requireRoleAction(
        snapshot: GatewaySnapshot,
        serverId: String,
        roleId: String,
        permission: Permission,
    ): AppError? {
        requireServerPermissions(snapshot, serverId, permission)?.let { return it }
        val server = snapshot.servers[serverId] ?: return unavailable()
        val role = server.roles[roleId] ?: return unavailable()
        return requireRoleBelowActor(snapshot, server, role)
    }

    public fun requireMemberAction(
        snapshot: GatewaySnapshot,
        serverId: String,
        userId: String,
        permission: Permission,
        prohibitSelf: Boolean = false,
    ): AppError? {
        requireServerPermissions(snapshot, serverId, permission)?.let { return it }
        val server = snapshot.servers[serverId] ?: return unavailable()
        val actorId = snapshot.currentUser.id
        if (prohibitSelf && userId == actorId) return unauthorized()
        if (userId == server.ownerId && userId != actorId) return unauthorized()
        val target = snapshot.members[MemberId(serverId, userId)] ?: return unavailable()
        return requireMemberBelowActor(snapshot, server, target)
    }

    public fun requireMemberEdit(
        snapshot: GatewaySnapshot,
        serverId: String,
        userId: String,
        request: MemberEditRequest,
    ): AppError? {
        val server = snapshot.servers[serverId] ?: return unavailable()
        val actorId = snapshot.currentUser.id
        val isSelf = userId == actorId
        val target = snapshot.members[MemberId(serverId, userId)] ?: return unavailable()
        val required = mutableSetOf<Permission>()

        if (request.nickname.changed || request.pronouns.changed) {
            required += if (isSelf) Permission.CHANGE_NICKNAME else Permission.MANAGE_NICKNAMES
        }
        if (request.avatarFileId.changed) {
            if (isSelf) {
                required += Permission.CHANGE_AVATAR
            } else {
                if (request.avatarFileId !is FieldUpdate.Clear) return unauthorized()
                required += Permission.REMOVE_AVATARS
            }
        }
        if (request.roleIds.changed) required += Permission.ASSIGN_ROLES
        if (request.timeoutUntil.changed) required += Permission.TIMEOUT_MEMBERS
        if (request.canPublish.changed) required += Permission.MUTE_MEMBERS
        if (request.canReceive.changed) required += Permission.DEAFEN_MEMBERS
        if (request.voiceChannelId.changed) required += Permission.MOVE_MEMBERS

        requireServerPermissions(snapshot, serverId, *required.toTypedArray())?.let { return it }

        val changesTarget = request.hasChanges
        if (!isSelf && changesTarget) {
            if (userId == server.ownerId) return unauthorized()
            requireMemberBelowActor(snapshot, server, target)?.let { return it }
        }

        if (request.roleIds.changed) {
            if (isSelf && !bypassesHierarchy(snapshot, server)) return unauthorized()
            requireAssignableRoles(snapshot, server, request.roleIds)?.let { return it }
        }
        return null
    }

    private fun requireRoleBelowActor(
        snapshot: GatewaySnapshot,
        server: Server,
        role: Role,
    ): AppError? {
        if (bypassesHierarchy(snapshot, server)) return null
        val actorRank = actorHighestRank(snapshot, server) ?: return unauthorized()
        val targetRank = role.rank ?: return unavailable()
        return if (actorRank < targetRank) null else unauthorized()
    }

    private fun requireMemberBelowActor(
        snapshot: GatewaySnapshot,
        server: Server,
        target: Member,
    ): AppError? {
        if (target.id.userId == snapshot.currentUser.id || bypassesHierarchy(snapshot, server)) return null
        val actorRank = actorHighestRank(snapshot, server) ?: return unauthorized()
        val targetRank = memberHighestRank(server, target) ?: return unavailable()
        return if (actorRank < targetRank) null else unauthorized()
    }

    private fun requireAssignableRoles(
        snapshot: GatewaySnapshot,
        server: Server,
        update: FieldUpdate<List<String>>,
    ): AppError? {
        if (update !is FieldUpdate.Set || bypassesHierarchy(snapshot, server)) return null
        val actorRank = actorHighestRank(snapshot, server) ?: return unauthorized()
        for (roleId in update.value) {
            val rank = server.roles[roleId]?.rank ?: return unavailable()
            if (rank <= actorRank) return unauthorized()
        }
        return null
    }

    private fun actorHighestRank(snapshot: GatewaySnapshot, server: Server): Long? {
        val actor = snapshot.members[MemberId(server.id, snapshot.currentUser.id)] ?: return null
        return memberHighestRank(server, actor)
    }

    private fun memberHighestRank(server: Server, member: Member): Long? {
        if (member.roleIds.isEmpty()) return Long.MAX_VALUE
        val roles = member.roleIds.map { roleId -> server.roles[roleId] ?: return null }
        if (roles.any { it.rank == null }) return null
        return roles.minOf { it.rank!! }
    }

    private fun bypassesHierarchy(snapshot: GatewaySnapshot, server: Server): Boolean =
        snapshot.currentUser.privileged || server.ownerId == snapshot.currentUser.id

    private val FieldUpdate<*>.changed: Boolean
        get() = this !is FieldUpdate.Unchanged

    private val MemberEditRequest.hasChanges: Boolean
        get() = nickname.changed || pronouns.changed || avatarFileId.changed || roleIds.changed ||
                timeoutUntil.changed || canPublish.changed || canReceive.changed || voiceChannelId.changed

    private fun unauthorized(): AppError = AppError(
        code = AppErrorCode.UNAUTHORIZED,
        message = "You are not authorized to perform this community action.",
        retryable = false,
    )

    private fun unavailable(): AppError = AppError(
        code = AppErrorCode.NOT_FOUND,
        message = "The requested community resource is unavailable.",
        retryable = false,
    )
}

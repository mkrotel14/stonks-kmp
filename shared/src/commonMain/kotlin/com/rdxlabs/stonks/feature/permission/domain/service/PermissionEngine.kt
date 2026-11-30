package com.rdxlabs.stonks.feature.permission.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.model.Member
import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User
import com.rdxlabs.stonks.feature.permission.domain.model.EffectivePermissions
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionScope
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionSet
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionUnavailableReason
import kotlinx.datetime.Instant

public class PermissionEngine(
    private val clock: PermissionClock = SystemPermissionClock,
) {
    public fun evaluateServer(
        snapshot: GatewaySnapshot,
        serverId: String,
        userId: String = snapshot.currentUser.id,
    ): PermissionEvaluation {
        val user = snapshot.user(userId)
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.USER_NOT_FOUND)
        val server = snapshot.servers[serverId]
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.SERVER_NOT_FOUND)
        if (user.privileged || server.ownerId == user.id) {
            return available(PermissionSet.ALL_SAFE, PermissionScope.SERVER, restrictedByTimeout = false)
        }
        val member = snapshot.members[MemberId(server.id, user.id)]
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.MEMBER_NOT_FOUND)
        val timedOut = member.isTimedOut()
        val values = serverPermissions(server, member).let { permissions ->
            if (timedOut) permissions.restrictTo(PermissionSet.VIEW_ONLY) else permissions
        }
        return available(values, PermissionScope.SERVER, timedOut)
    }

    public fun evaluateChannel(
        snapshot: GatewaySnapshot,
        channelId: String,
        userId: String = snapshot.currentUser.id,
    ): PermissionEvaluation {
        val user = snapshot.user(userId)
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.USER_NOT_FOUND)
        val channel = snapshot.channels[channelId]
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.CHANNEL_NOT_FOUND)
        if (user.privileged || channel.type == SAVED_MESSAGES) {
            return available(PermissionSet.ALL_SAFE, PermissionScope.CHANNEL, restrictedByTimeout = false)
        }
        if (channel.serverId == null) {
            val values = when {
                channel.type != GROUP -> PermissionSet.DIRECT_MESSAGE
                channel.ownerId == user.id -> PermissionSet.ALL_SAFE
                channel.permissions != null -> PermissionSet.fromRaw(channel.permissions)
                else -> PermissionSet.DIRECT_MESSAGE
            }
            return available(values, PermissionScope.CHANNEL, restrictedByTimeout = false)
        }
        return evaluateServerChannel(snapshot, user, channel)
    }

    private fun evaluateServerChannel(
        snapshot: GatewaySnapshot,
        user: User,
        channel: Channel,
    ): PermissionEvaluation {
        val server = snapshot.servers[channel.serverId]
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.SERVER_CONTEXT_MISSING)
        if (server.ownerId == user.id) {
            return available(PermissionSet.ALL_SAFE, PermissionScope.CHANNEL, restrictedByTimeout = false)
        }
        val member = snapshot.members[MemberId(server.id, user.id)]
            ?: return PermissionEvaluation.Unavailable(PermissionUnavailableReason.MEMBER_NOT_FOUND)
        val roles = orderedRoles(server, member)
        var values = PermissionSet.fromRaw(server.defaultPermissions)
        values = values.apply(channel.defaultPermissions)
        roles.forEach { (_, role) -> values = values.apply(role.permissions) }
        roles.forEach { (roleId, _) -> values = values.apply(channel.rolePermissions[roleId]) }
        val timedOut = member.isTimedOut()
        if (timedOut) values = values.restrictTo(PermissionSet.VIEW_ONLY)
        if (!values.containsAll(com.rdxlabs.stonks.feature.permission.domain.model.Permission.VIEW_CHANNEL)) {
            values = PermissionSet.NONE
        }
        return available(values, PermissionScope.CHANNEL, timedOut)
    }

    private fun serverPermissions(server: Server, member: Member): PermissionSet {
        var values = PermissionSet.fromRaw(server.defaultPermissions)
        orderedRoles(server, member).forEach { (_, role) -> values = values.apply(role.permissions) }
        return values
    }

    private fun orderedRoles(server: Server, member: Member): List<Pair<String, Role>> = member.roleIds
        .mapIndexedNotNull { index, roleId -> server.roles[roleId]?.let { IndexedRole(index, roleId, it) } }
        .sortedWith(compareByDescending<IndexedRole> { it.role.rank ?: 0 }.thenBy { it.index })
        .map { it.roleId to it.role }

    private fun Member.isTimedOut(): Boolean {
        val expiresAt = timeout?.let { value -> runCatching { Instant.parse(value).toEpochMilliseconds() }.getOrNull() }
            ?: return false
        return expiresAt > clock.nowEpochMilliseconds()
    }

    private fun PermissionSet.apply(rule: PermissionOverride?): PermissionSet =
        rule?.let { apply(it.allow, it.deny) } ?: this

    private fun PermissionSet.restrictTo(maximum: PermissionSet): PermissionSet =
        PermissionSet.fromRaw(rawValue and maximum.rawValue)

    private fun available(
        values: PermissionSet,
        scope: PermissionScope,
        restrictedByTimeout: Boolean,
    ): PermissionEvaluation.Available = PermissionEvaluation.Available(
        EffectivePermissions(values, scope, restrictedByTimeout),
    )

    private data class IndexedRole(val index: Int, val roleId: String, val role: Role)

    private companion object {
        const val SAVED_MESSAGES: String = "SavedMessages"
        const val GROUP: String = "Group"
    }
}

private fun GatewaySnapshot.user(userId: String): User? =
    if (currentUser.id == userId) currentUser else users[userId]

package com.rdxlabs.stonks.feature.permission.domain.service

import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.permission.domain.model.EffectivePermissions
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionScope
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionSet
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionUnavailableReason
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.CHANNEL_ID
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.CURRENT_USER_ID
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.NOW
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.SERVER_ID
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.bits
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.channel
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.fixedClock
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.member
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.override
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.role
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.server
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.snapshot
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.user
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PermissionEngineTest {
    private val engine = PermissionEngine(fixedClock)

    @Test
    fun serverEvaluationStartsWithSanitizedDefaultPermissions() {
        val defaults = bits(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE) or (1L shl 58)
        val permissions = engine.evaluateServer(
            snapshot(servers = mapOf(SERVER_ID to server(defaultPermissions = defaults))),
            SERVER_ID,
        ).available()

        assertEquals(PermissionSet.of(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE), permissions.values)
        assertEquals(PermissionScope.SERVER, permissions.scope)
        assertFalse(permissions.restrictedByTimeout)
    }

    @Test
    fun serverRolesApplyByDescendingRankIncludingNullRank() {
        val high = role(
            id = "high",
            rank = 10,
            permissions = override(deny = Permission.SEND_MESSAGE.mask),
        )
        val nullRank = role(
            id = "null-rank",
            rank = null,
            permissions = override(allow = Permission.SEND_MESSAGE.mask),
        )
        val configuredServer = server(
            defaultPermissions = bits(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE),
            roles = mapOf(high.id to high, nullRank.id to nullRank),
        )
        val configuredMember = member(roleIds = listOf(nullRank.id, high.id))

        val permissions = engine.evaluateServer(
            snapshot(
                servers = mapOf(SERVER_ID to configuredServer),
                members = mapOf(configuredMember.id to configuredMember),
            ),
            SERVER_ID,
        ).available()

        assertTrue(permissions.allows(Permission.SEND_MESSAGE))
    }

    @Test
    fun equalRankRolesUseMemberOrderAsTheStableTieBreaker() {
        val deny = role("deny", rank = 4, permissions = override(deny = Permission.SEND_MESSAGE.mask))
        val allow = role("allow", rank = 4, permissions = override(allow = Permission.SEND_MESSAGE.mask))
        val configuredServer = server(
            defaultPermissions = bits(Permission.VIEW_CHANNEL),
            roles = mapOf(deny.id to deny, allow.id to allow),
        )

        fun evaluate(roleIds: List<String>): EffectivePermissions {
            val configuredMember = member(roleIds = roleIds)
            return engine.evaluateServer(
                snapshot(
                    servers = mapOf(SERVER_ID to configuredServer),
                    members = mapOf(configuredMember.id to configuredMember),
                ),
                SERVER_ID,
            ).available()
        }

        assertTrue(evaluate(listOf(deny.id, allow.id)).allows(Permission.SEND_MESSAGE))
        assertFalse(evaluate(listOf(allow.id, deny.id)).allows(Permission.SEND_MESSAGE))
    }

    @Test
    fun unknownAndMissingMemberRolesAreIgnored() {
        val known = role("known", permissions = override(allow = Permission.REACT.mask))
        val configuredServer = server(roles = mapOf(known.id to known))
        val configuredMember = member(roleIds = listOf("missing", known.id, "unknown"))

        val permissions = engine.evaluateServer(
            snapshot(
                servers = mapOf(SERVER_ID to configuredServer),
                members = mapOf(configuredMember.id to configuredMember),
            ),
            SERVER_ID,
        ).available()

        assertEquals(PermissionSet.of(Permission.VIEW_CHANNEL, Permission.REACT), permissions.values)
    }

    @Test
    fun serverOwnerAndPrivilegedUserBypassMembershipAndReceiveAllPermissions() {
        val ownerSnapshot = snapshot(
            currentUser = user(id = "owner"),
            members = emptyMap(),
        )
        val privileged = user(id = "staff", privileged = true)
        val privilegedSnapshot = snapshot(
            users = mapOf(privileged.id to privileged),
            members = emptyMap(),
        )

        val ownerPermissions = engine.evaluateServer(ownerSnapshot, SERVER_ID).available()
        val privilegedPermissions = engine.evaluateServer(privilegedSnapshot, SERVER_ID, privileged.id).available()

        assertEquals(PermissionSet.ALL_SAFE, ownerPermissions.values)
        assertEquals(PermissionSet.ALL_SAFE, privilegedPermissions.values)
        assertFalse(ownerPermissions.restrictedByTimeout)
        assertFalse(privilegedPermissions.restrictedByTimeout)
    }

    @Test
    fun serverEvaluationReportsMissingUserServerAndMember() {
        assertUnavailable(
            engine.evaluateServer(snapshot(), SERVER_ID, userId = "missing"),
            PermissionUnavailableReason.USER_NOT_FOUND,
        )
        assertUnavailable(
            engine.evaluateServer(snapshot(servers = emptyMap()), "missing"),
            PermissionUnavailableReason.SERVER_NOT_FOUND,
        )
        assertUnavailable(
            engine.evaluateServer(snapshot(members = emptyMap()), SERVER_ID),
            PermissionUnavailableReason.MEMBER_NOT_FOUND,
        )
    }

    @Test
    fun activeTimeoutRestrictsServerPermissionsToViewOnlyUsingInjectedClock() {
        val timedOutMember = member(timeout = "2100-01-01T00:00:00Z")
        val configuredServer = server(
            defaultPermissions = bits(
                Permission.VIEW_CHANNEL,
                Permission.READ_MESSAGE_HISTORY,
                Permission.SEND_MESSAGE,
            ),
        )
        val permissions = engine.evaluateServer(
            snapshot(
                servers = mapOf(SERVER_ID to configuredServer),
                members = mapOf(timedOutMember.id to timedOutMember),
            ),
            SERVER_ID,
        ).available()

        assertEquals(PermissionSet.VIEW_ONLY, permissions.values)
        assertTrue(permissions.restrictedByTimeout)
    }

    @Test
    fun expiredBoundaryAndInvalidTimeoutsDoNotRestrictServerPermissions() {
        val configuredServer = server(
            defaultPermissions = bits(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE),
        )
        val timeoutValues = listOf(
            "2000-01-01T00:00:00Z",
            "2023-11-14T22:13:20Z",
            "not-an-instant",
        )

        timeoutValues.forEach { timeout ->
            val configuredMember = member(timeout = timeout)
            val permissions = engine.evaluateServer(
                snapshot(
                    servers = mapOf(SERVER_ID to configuredServer),
                    members = mapOf(configuredMember.id to configuredMember),
                ),
                SERVER_ID,
            ).available()

            assertTrue(permissions.allows(Permission.SEND_MESSAGE), timeout)
            assertFalse(permissions.restrictedByTimeout, timeout)
        }
        assertEquals(NOW, fixedClock.nowEpochMilliseconds())
    }

    @Test
    fun serverChannelLayersDefaultsThenRolesThenChannelRoleOverrides() {
        val moderator = role(
            id = "moderator",
            permissions = override(
                allow = Permission.SEND_MESSAGE.mask,
                deny = Permission.READ_MESSAGE_HISTORY.mask,
            ),
        )
        val configuredServer = server(
            defaultPermissions = bits(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE),
            roles = mapOf(moderator.id to moderator),
        )
        val configuredChannel = channel(
            defaultPermissions = override(
                allow = Permission.READ_MESSAGE_HISTORY.mask,
                deny = Permission.SEND_MESSAGE.mask,
            ),
            rolePermissions = mapOf(
                moderator.id to override(
                    allow = Permission.READ_MESSAGE_HISTORY.mask,
                    deny = Permission.SEND_MESSAGE.mask,
                ),
            ),
        )
        val configuredMember = member(roleIds = listOf(moderator.id))

        val permissions = engine.evaluateChannel(
            snapshot(
                servers = mapOf(SERVER_ID to configuredServer),
                channels = mapOf(CHANNEL_ID to configuredChannel),
                members = mapOf(configuredMember.id to configuredMember),
            ),
            CHANNEL_ID,
        ).available()

        assertTrue(permissions.allowsAll(Permission.VIEW_CHANNEL, Permission.READ_MESSAGE_HISTORY))
        assertFalse(permissions.allows(Permission.SEND_MESSAGE))
        assertEquals(PermissionScope.CHANNEL, permissions.scope)
    }

    @Test
    fun missingViewChannelPermissionGatesEveryChannelPermission() {
        val configuredServer = server(defaultPermissions = bits(Permission.SEND_MESSAGE, Permission.REACT))

        val permissions = engine.evaluateChannel(
            snapshot(servers = mapOf(SERVER_ID to configuredServer)),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.NONE, permissions.values)
    }

    @Test
    fun serverChannelOwnerBypassesOverridesAndTimeout() {
        val owner = user(id = "owner")
        val timedOutOwner = member(userId = owner.id, timeout = "2100-01-01T00:00:00Z")
        val permissions = engine.evaluateChannel(
            snapshot(
                currentUser = owner,
                members = mapOf(timedOutOwner.id to timedOutOwner),
            ),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.ALL_SAFE, permissions.values)
        assertFalse(permissions.restrictedByTimeout)
    }

    @Test
    fun activeTimeoutRestrictsServerChannelBeforeViewGate() {
        val timedOutMember = member(timeout = "2100-01-01T00:00:00Z")
        val configuredServer = server(
            defaultPermissions = bits(
                Permission.VIEW_CHANNEL,
                Permission.READ_MESSAGE_HISTORY,
                Permission.SEND_MESSAGE,
            ),
        )
        val permissions = engine.evaluateChannel(
            snapshot(
                servers = mapOf(SERVER_ID to configuredServer),
                members = mapOf(timedOutMember.id to timedOutMember),
            ),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.VIEW_ONLY, permissions.values)
        assertTrue(permissions.restrictedByTimeout)
    }

    @Test
    fun savedMessagesAndPrivilegedUsersReceiveAllChannelPermissions() {
        val saved = channel(type = "SavedMessages", serverId = "missing")
        val privileged = user(id = "staff", privileged = true)
        val ordinaryResult = engine.evaluateChannel(
            snapshot(channels = mapOf(CHANNEL_ID to saved)),
            CHANNEL_ID,
        ).available()
        val privilegedResult = engine.evaluateChannel(
            snapshot(
                currentUser = privileged,
                channels = mapOf(CHANNEL_ID to channel(serverId = "missing")),
                members = emptyMap(),
            ),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.ALL_SAFE, ordinaryResult.values)
        assertEquals(PermissionSet.ALL_SAFE, privilegedResult.values)
    }

    @Test
    fun directMessageUsesTheDirectMessagePermissionSet() {
        val directMessage = channel(type = "DirectMessage", serverId = null)

        val permissions = engine.evaluateChannel(
            snapshot(channels = mapOf(CHANNEL_ID to directMessage)),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.DIRECT_MESSAGE, permissions.values)
        assertFalse(permissions.restrictedByTimeout)
    }

    @Test
    fun groupOwnerReceivesAllPermissions() {
        val group = channel(type = "Group", serverId = null, ownerId = CURRENT_USER_ID)

        val permissions = engine.evaluateChannel(
            snapshot(channels = mapOf(CHANNEL_ID to group)),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.ALL_SAFE, permissions.values)
    }

    @Test
    fun groupMemberUsesSanitizedExplicitPermissionMask() {
        val explicit = bits(Permission.VIEW_CHANNEL, Permission.REACT) or (1L shl 60)
        val group = channel(
            type = "Group",
            serverId = null,
            ownerId = "owner",
            permissions = explicit,
        )

        val permissions = engine.evaluateChannel(
            snapshot(channels = mapOf(CHANNEL_ID to group)),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.of(Permission.VIEW_CHANNEL, Permission.REACT), permissions.values)
    }

    @Test
    fun groupMemberWithoutExplicitMaskUsesDirectMessageDefaults() {
        val group = channel(type = "Group", serverId = null, ownerId = "owner", permissions = null)

        val permissions = engine.evaluateChannel(
            snapshot(channels = mapOf(CHANNEL_ID to group)),
            CHANNEL_ID,
        ).available()

        assertEquals(PermissionSet.DIRECT_MESSAGE, permissions.values)
    }

    @Test
    fun channelEvaluationReportsMissingUserChannelServerContextAndMember() {
        assertUnavailable(
            engine.evaluateChannel(snapshot(), CHANNEL_ID, userId = "missing"),
            PermissionUnavailableReason.USER_NOT_FOUND,
        )
        assertUnavailable(
            engine.evaluateChannel(snapshot(channels = emptyMap()), "missing"),
            PermissionUnavailableReason.CHANNEL_NOT_FOUND,
        )
        assertUnavailable(
            engine.evaluateChannel(snapshot(servers = emptyMap()), CHANNEL_ID),
            PermissionUnavailableReason.SERVER_CONTEXT_MISSING,
        )
        assertUnavailable(
            engine.evaluateChannel(snapshot(members = emptyMap()), CHANNEL_ID),
            PermissionUnavailableReason.MEMBER_NOT_FOUND,
        )
    }

    @Test
    fun evaluationCanTargetAUserFromTheSnapshotUserMap() {
        val other = user(id = "other")
        val otherMember = member(userId = other.id)
        val permissions = engine.evaluateServer(
            snapshot(
                users = mapOf(other.id to other),
                members = mapOf(MemberId(SERVER_ID, other.id) to otherMember),
            ),
            SERVER_ID,
            other.id,
        ).available()

        assertTrue(permissions.allows(Permission.VIEW_CHANNEL))
    }

    private fun PermissionEvaluation.available(): EffectivePermissions =
        assertIs<PermissionEvaluation.Available>(this).permissions

    private fun assertUnavailable(
        evaluation: PermissionEvaluation,
        expectedReason: PermissionUnavailableReason,
    ) {
        assertEquals(
            expectedReason,
            assertIs<PermissionEvaluation.Unavailable>(evaluation).reason,
        )
    }
}

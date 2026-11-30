package com.rdxlabs.stonks.feature.permission.domain.usecase

import com.rdxlabs.stonks.feature.gateway.domain.model.MemberId
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionDecision
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionEvaluation
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionSet
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionUnavailableReason
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.CHANNEL_ID
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.SERVER_ID
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.bits
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.channel
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.fixedClock
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.member
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.server
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.snapshot
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionFixtures.user
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PermissionUseCasesTest {
    private val engine = PermissionEngine(fixedClock)
    private val getServerPermissions = GetServerPermissionsUseCase(engine)
    private val getChannelPermissions = GetChannelPermissionsUseCase(engine)
    private val checkServerPermissions = CheckServerPermissionsUseCase(engine)
    private val checkChannelPermissions = CheckChannelPermissionsUseCase(engine)

    @Test
    fun getUseCasesReturnTheEngineEvaluations() {
        val snapshot = snapshot()

        assertEquals(
            engine.evaluateServer(snapshot, SERVER_ID),
            getServerPermissions(snapshot, SERVER_ID),
        )
        assertEquals(
            engine.evaluateChannel(snapshot, CHANNEL_ID),
            getChannelPermissions(snapshot, CHANNEL_ID),
        )
    }

    @Test
    fun getUseCasesForwardAnExplicitUserId() {
        val other = user(id = "other", privileged = true)
        val snapshot = snapshot(users = mapOf(other.id to other), members = emptyMap())

        val serverPermissions = assertIs<PermissionEvaluation.Available>(
            getServerPermissions(snapshot, SERVER_ID, other.id),
        ).permissions
        val channelPermissions = assertIs<PermissionEvaluation.Available>(
            getChannelPermissions(snapshot, CHANNEL_ID, other.id),
        ).permissions

        assertEquals(PermissionSet.ALL_SAFE, serverPermissions.values)
        assertEquals(PermissionSet.ALL_SAFE, channelPermissions.values)
    }

    @Test
    fun serverCheckAllowsOnlyWhenEveryRequestedPermissionIsPresent() {
        val configuredServer = server(
            defaultPermissions = bits(
                Permission.VIEW_CHANNEL,
                Permission.READ_MESSAGE_HISTORY,
                Permission.SEND_MESSAGE,
            ),
        )
        val snapshot = snapshot(servers = mapOf(SERVER_ID to configuredServer))

        val allowed = assertIs<PermissionDecision.Allowed>(
            checkServerPermissions(
                snapshot,
                SERVER_ID,
                Permission.VIEW_CHANNEL,
                Permission.SEND_MESSAGE,
            ),
        )
        val denied = assertIs<PermissionDecision.Denied>(
            checkServerPermissions(
                snapshot,
                SERVER_ID,
                Permission.VIEW_CHANNEL,
                Permission.REACT,
            ),
        )

        assertEquals(allowed.permissions, denied.permissions)
        assertEquals(configuredServer.defaultPermissions, allowed.permissions.values.rawValue)
    }

    @Test
    fun channelCheckAllowsOnlyWhenEveryRequestedPermissionIsPresent() {
        val directMessage = channel(type = "DirectMessage", serverId = null)
        val snapshot = snapshot(channels = mapOf(CHANNEL_ID to directMessage))

        assertIs<PermissionDecision.Allowed>(
            checkChannelPermissions(
                snapshot,
                CHANNEL_ID,
                Permission.VIEW_CHANNEL,
                Permission.SEND_MESSAGE,
                Permission.UPLOAD_FILES,
            ),
        )
        assertIs<PermissionDecision.Denied>(
            checkChannelPermissions(
                snapshot,
                CHANNEL_ID,
                Permission.VIEW_CHANNEL,
                Permission.BAN_MEMBERS,
            ),
        )
    }

    @Test
    fun emptyPermissionRequirementsAreAllowed() {
        assertIs<PermissionDecision.Allowed>(checkServerPermissions(snapshot(), SERVER_ID))
        assertIs<PermissionDecision.Allowed>(checkChannelPermissions(snapshot(), CHANNEL_ID))
    }

    @Test
    fun checkUseCasesPreserveUnavailableReasons() {
        val serverDecision = assertIs<PermissionDecision.Unavailable>(
            checkServerPermissions(snapshot(servers = emptyMap()), SERVER_ID),
        )
        val channelDecision = assertIs<PermissionDecision.Unavailable>(
            checkChannelPermissions(snapshot(channels = emptyMap()), CHANNEL_ID),
        )

        assertEquals(PermissionUnavailableReason.SERVER_NOT_FOUND, serverDecision.reason)
        assertEquals(PermissionUnavailableReason.CHANNEL_NOT_FOUND, channelDecision.reason)
    }

    @Test
    fun checkUseCasesForwardExplicitUserForMultiPermissionDecisions() {
        val other = user(id = "other")
        val otherMember = member(userId = other.id)
        val configuredServer = server(
            defaultPermissions = bits(Permission.VIEW_CHANNEL, Permission.REACT),
        )
        val snapshot = snapshot(
            users = mapOf(other.id to other),
            servers = mapOf(SERVER_ID to configuredServer),
            members = mapOf(MemberId(SERVER_ID, other.id) to otherMember),
        )

        assertIs<PermissionDecision.Allowed>(
            checkServerPermissions(
                snapshot,
                SERVER_ID,
                Permission.VIEW_CHANNEL,
                Permission.REACT,
                userId = other.id,
            ),
        )
        assertIs<PermissionDecision.Allowed>(
            checkChannelPermissions(
                snapshot,
                CHANNEL_ID,
                Permission.VIEW_CHANNEL,
                Permission.REACT,
                userId = other.id,
            ),
        )
    }
}

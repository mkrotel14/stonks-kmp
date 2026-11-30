package com.rdxlabs.stonks.feature.permission.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PermissionTest {
    @Test
    fun everyPermissionHasItsProtocolBitValue() {
        val expected = mapOf(
            Permission.MANAGE_CHANNEL to (1L shl 0),
            Permission.MANAGE_SERVER to (1L shl 1),
            Permission.MANAGE_PERMISSIONS to (1L shl 2),
            Permission.MANAGE_ROLE to (1L shl 3),
            Permission.MANAGE_CUSTOMIZATION to (1L shl 4),
            Permission.KICK_MEMBERS to (1L shl 6),
            Permission.BAN_MEMBERS to (1L shl 7),
            Permission.TIMEOUT_MEMBERS to (1L shl 8),
            Permission.ASSIGN_ROLES to (1L shl 9),
            Permission.CHANGE_NICKNAME to (1L shl 10),
            Permission.MANAGE_NICKNAMES to (1L shl 11),
            Permission.CHANGE_AVATAR to (1L shl 12),
            Permission.REMOVE_AVATARS to (1L shl 13),
            Permission.VIEW_CHANNEL to (1L shl 20),
            Permission.READ_MESSAGE_HISTORY to (1L shl 21),
            Permission.SEND_MESSAGE to (1L shl 22),
            Permission.MANAGE_MESSAGES to (1L shl 23),
            Permission.MANAGE_WEBHOOKS to (1L shl 24),
            Permission.INVITE_OTHERS to (1L shl 25),
            Permission.SEND_EMBEDS to (1L shl 26),
            Permission.UPLOAD_FILES to (1L shl 27),
            Permission.MASQUERADE to (1L shl 28),
            Permission.REACT to (1L shl 29),
            Permission.CONNECT to (1L shl 30),
            Permission.SPEAK to (1L shl 31),
            Permission.VIDEO to (1L shl 32),
            Permission.MUTE_MEMBERS to (1L shl 33),
            Permission.DEAFEN_MEMBERS to (1L shl 34),
            Permission.MOVE_MEMBERS to (1L shl 35),
            Permission.LISTEN to (1L shl 36),
            Permission.MENTION_EVERYONE to (1L shl 37),
            Permission.MENTION_ROLES to (1L shl 38),
            Permission.BYPASS_SLOWMODE to (1L shl 39),
            Permission.VIEW_AUDIT_LOGS to (1L shl 40),
        )

        assertEquals(Permission.entries.size, expected.size)
        Permission.entries.forEach { permission ->
            assertEquals(expected.getValue(permission), permission.mask, permission.name)
        }
    }

    @Test
    fun permissionBitsAreUniquePositiveSingleBitsInsideTheSafeRange() {
        val masks = Permission.entries.map(Permission::mask)

        assertEquals(masks.size, masks.toSet().size)
        masks.forEach { mask ->
            assertTrue(mask > 0)
            assertEquals(0L, mask and (mask - 1), "Expected $mask to contain exactly one bit")
            assertEquals(mask, mask and PermissionSet.ALL_SAFE_MASK)
        }
    }
}

package com.rdxlabs.stonks.feature.permission.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionSetTest {
    @Test
    fun constructorRejectsNegativeAndOutOfSafeRangeValues() {
        assertFailsWith<IllegalArgumentException> { PermissionSet(-1) }
        assertFailsWith<IllegalArgumentException> { PermissionSet(1L shl 52) }
        assertEquals(PermissionSet.ALL_SAFE_MASK, PermissionSet(PermissionSet.ALL_SAFE_MASK).rawValue)
    }

    @Test
    fun fromRawSanitizesUnsupportedBitsAndFailsClosedForNegativeValues() {
        assertEquals(PermissionSet.NONE, PermissionSet.fromRaw(1L shl 52))
        assertEquals(PermissionSet.NONE, PermissionSet.fromRaw(-1))
        assertEquals(
            PermissionSet.of(Permission.SEND_MESSAGE),
            PermissionSet.fromRaw((1L shl 60) or Permission.SEND_MESSAGE.mask),
        )
    }

    @Test
    fun ofWithWithoutAndContainmentComposeWithoutMutation() {
        val original = PermissionSet.of(Permission.VIEW_CHANNEL)
        val expanded = original.with(Permission.SEND_MESSAGE)
        val reduced = expanded.without(Permission.VIEW_CHANNEL)

        assertTrue(Permission.VIEW_CHANNEL in original)
        assertFalse(Permission.SEND_MESSAGE in original)
        assertTrue(expanded.containsAll(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE))
        assertTrue(expanded.containsAll())
        assertEquals(PermissionSet.of(Permission.SEND_MESSAGE), reduced)
        assertFalse(Permission.VIEW_CHANNEL in reduced)
    }

    @Test
    fun applyAddsAllowedBitsRemovesDeniedBitsAndGivesDenyPrecedence() {
        val initial = PermissionSet.of(Permission.VIEW_CHANNEL, Permission.READ_MESSAGE_HISTORY)
        val result = initial.apply(
            allow = Permission.SEND_MESSAGE.mask or Permission.REACT.mask,
            deny = Permission.READ_MESSAGE_HISTORY.mask or Permission.REACT.mask,
        )

        assertTrue(result.containsAll(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE))
        assertFalse(Permission.READ_MESSAGE_HISTORY in result)
        assertFalse(Permission.REACT in result)
        assertEquals(result, result.apply(allow = 0, deny = 0))
    }

    @Test
    fun applySanitizesUnsupportedAllowBits() {
        val result = PermissionSet.NONE.apply(
            allow = (1L shl 55) or Permission.CONNECT.mask,
            deny = 0,
        )

        assertEquals(PermissionSet.of(Permission.CONNECT), result)
    }

    @Test
    fun predefinedSetsHaveTheirDocumentedComposition() {
        assertEquals(0L, PermissionSet.NONE.rawValue)
        assertTrue(PermissionSet.ALL_SAFE.containsAll(*Permission.entries.toTypedArray()))
        assertEquals(
            PermissionSet.of(Permission.VIEW_CHANNEL, Permission.READ_MESSAGE_HISTORY),
            PermissionSet.VIEW_ONLY,
        )
        assertEquals(
            PermissionSet.of(
                Permission.VIEW_CHANNEL,
                Permission.READ_MESSAGE_HISTORY,
                Permission.SEND_MESSAGE,
                Permission.INVITE_OTHERS,
                Permission.SEND_EMBEDS,
                Permission.UPLOAD_FILES,
                Permission.CONNECT,
                Permission.SPEAK,
                Permission.VIDEO,
                Permission.LISTEN,
                Permission.REACT,
                Permission.MANAGE_CHANNEL,
            ),
            PermissionSet.DIRECT_MESSAGE,
        )
    }

    @Test
    fun effectivePermissionsDelegateSingleAndMultipleChecks() {
        val effective = EffectivePermissions(
            values = PermissionSet.of(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE),
            scope = PermissionScope.CHANNEL,
            restrictedByTimeout = false,
        )

        assertTrue(effective.allows(Permission.VIEW_CHANNEL))
        assertTrue(effective.allowsAll(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGE))
        assertFalse(effective.allowsAll(Permission.VIEW_CHANNEL, Permission.REACT))
    }
}

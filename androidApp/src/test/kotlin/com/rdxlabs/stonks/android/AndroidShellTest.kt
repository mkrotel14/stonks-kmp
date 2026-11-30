package com.rdxlabs.stonks.android

import com.rdxlabs.stonks.core.version.SharedLibrary
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidShellTest {
    @Test
    fun consumesTheVersionedSharedLibrary() {
        assertEquals(1, SharedLibrary.MAJOR_VERSION)
    }
}

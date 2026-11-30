package com.rdxlabs.stonks.core.version

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedLibraryTest {
    @Test
    fun exposesThePublishedVersion() {
        assertEquals("1.4.0", SharedLibrary.VERSION)
        assertEquals(1, SharedLibrary.MAJOR_VERSION)
    }
}

package com.rdxlabs.stonks.core.version

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedLibraryTest {
    @Test
    fun exposesThePublishedMajorVersion() {
        val version = SemanticVersion.parse(SharedLibrary.VERSION)
        assertEquals(1, version.major)
        assertEquals(version.major, SharedLibrary.MAJOR_VERSION)
    }
}

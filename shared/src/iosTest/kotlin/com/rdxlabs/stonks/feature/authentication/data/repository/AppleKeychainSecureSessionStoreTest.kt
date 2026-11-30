package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppleKeychainSecureSessionStoreTest {
    @Test
    fun writesUpdatesIsolatesAndRemovesCredentials() = runTest {
        val service = "com.rdxlabs.stonks.test.${NSUUID().UUIDString}"
        val store = AppleSecureSessionStoreFactory.create(service)
        val firstDeployment = "https://first.example/api"
        val secondDeployment = "https://second.example/api"

        try {
            assertNull(store.read(firstDeployment))

            store.write(firstDeployment, SessionCredential("first-token", "first-session"))
            store.write(secondDeployment, SessionCredential("second-token", "second-session"))
            assertEquals(
                SessionCredential("first-token", "first-session"),
                store.read(firstDeployment),
            )
            assertEquals(
                SessionCredential("second-token", "second-session"),
                store.read(secondDeployment),
            )

            store.write(firstDeployment, SessionCredential("updated-token", "updated-session"))
            assertEquals(
                SessionCredential("updated-token", "updated-session"),
                store.read(firstDeployment),
            )

            store.remove(firstDeployment)
            store.remove(firstDeployment)
            assertNull(store.read(firstDeployment))
            assertEquals(
                SessionCredential("second-token", "second-session"),
                store.read(secondDeployment),
            )
        } finally {
            store.remove(firstDeployment)
            store.remove(secondDeployment)
        }
    }
}

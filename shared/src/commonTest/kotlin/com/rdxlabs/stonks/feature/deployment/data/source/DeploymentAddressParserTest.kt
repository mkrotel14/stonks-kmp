package com.rdxlabs.stonks.feature.deployment.data.source

import com.rdxlabs.stonks.core.error.DataException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeploymentAddressParserTest {
    @Test
    fun derivesCandidatesUsingKotlinUrlRules() {
        assertEquals(
            listOf("https://chat.example.com/api"),
            DeploymentAddressParser.parse(" https://chat.example.com/app#channel ").apiCandidates,
        )
        assertEquals(
            listOf("https://example.com/api", "https://example.com/stoat"),
            DeploymentAddressParser.parse("https://example.com/stoat").apiCandidates,
        )
        assertEquals(
            listOf("https://api.example.com/custom", "https://api.example.com/api"),
            DeploymentAddressParser.parse("https://api.example.com/custom").apiCandidates,
        )
    }

    @Test
    fun mapsOfficialAddressesToTheCanonicalApi() {
        assertEquals(
            listOf(DeploymentAddressParser.OFFICIAL_API),
            DeploymentAddressParser.parse("https://stoat.chat/app").apiCandidates,
        )
    }

    @Test
    fun rejectsIncompleteUnsupportedAndCredentialedAddresses() {
        listOf("example.com", "not a URL", "file:///private/config.json").forEach { value ->
            assertFailsWith<DataException> { DeploymentAddressParser.parse(value) }
        }
        val failure = assertFailsWith<DataException> {
            DeploymentAddressParser.parse("https://person:secret@example.com")
        }
        assertEquals("Do not include credentials in the deployment address.", failure.message)
    }
}

package com.rdxlabs.stonks.feature.deployment.data.mapper

import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.deployment.data.dto.DeploymentConfigurationDto
import com.rdxlabs.stonks.feature.deployment.data.source.DeploymentAddressParser
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DeploymentConfigurationMapperTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun mapsAFullDiscoveryDocumentIntoTheDomain() {
        val dto = decode(
            """
            {
              "revolt":"0.8.7",
              "ws":"wss://chat.example.com/ws",
              "features":{
                "email":true,
                "invite_only":true,
                "captcha":{"enabled":true,"key":"site-key"},
                "autumn":{"url":"https://chat.example.com/autumn"},
                "january":{"url":"https://chat.example.com/january"},
                "gifbox":{"url":"https://chat.example.com/gifs"},
                "livekit":{"enabled":true}
              },
              "limits":{
                "new_user":{"file_upload_size_limits":{"attachments":8000000}},
                "default":{"file_upload_size_limits":{"attachments":20000000}},
                "global":{"body_limit_size":50000000}
              }
            }
            """,
        )

        val deployment = DeploymentConfigurationMapper.toDomain(
            DeploymentAddressParser.parse("https://chat.example.com/app"),
            "https://chat.example.com/api",
            dto,
        )

        assertEquals("https://chat.example.com", deployment.url)
        assertEquals("chat.example.com", deployment.displayName)
        assertEquals(8_000_000, deployment.capabilities.attachmentSizeLimit)
        assertTrue(deployment.capabilities.captcha.enabled)
        assertTrue(deployment.endpoints.livekitEnabled)
    }

    @Test
    fun rejectsMissingRequiredFieldsAndUnsafeEndpoints() {
        val address = DeploymentAddressParser.parse("https://chat.example.com")
        assertFailsWith<DataException> {
            DeploymentConfigurationMapper.toDomain(address, "https://chat.example.com/api", decode("""{"revolt":"1"}"""))
        }
        assertFailsWith<DataException> {
            DeploymentConfigurationMapper.toDomain(
                address,
                "https://chat.example.com/api",
                decode("""{"revolt":"1","ws":"file:///tmp/socket"}"""),
            )
        }
    }

    private fun decode(value: String): DeploymentConfigurationDto = json.decodeFromString(value)
}

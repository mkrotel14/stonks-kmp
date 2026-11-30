package com.rdxlabs.stonks.feature.gateway.data.protocol

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GatewayPayloadPolicyTest {
    @Test
    fun acceptsValuesAtDepthItemStringAndKeyBoundaries() {
        assertTrue(GatewayPayloadPolicy.isSafe(nestedArrays(12)))
        assertTrue(GatewayPayloadPolicy.isSafe(JsonArray(List(2_048) { JsonPrimitive(it) })))
        assertTrue(GatewayPayloadPolicy.isSafe(JsonPrimitive("x".repeat(32 * 1_024))))
        assertTrue(GatewayPayloadPolicy.isSafe(JsonObject(mapOf("k".repeat(128) to JsonPrimitive(true)))))
    }

    @Test
    fun rejectsValuesBeyondDepthItemStringAndKeyLimits() {
        assertFalse(GatewayPayloadPolicy.isSafe(nestedArrays(13)))
        assertFalse(GatewayPayloadPolicy.isSafe(JsonArray(List(2_049) { JsonPrimitive(it) })))
        assertFalse(GatewayPayloadPolicy.isSafe(JsonPrimitive("x".repeat(32 * 1_024 + 1))))
        assertFalse(GatewayPayloadPolicy.isSafe(JsonObject(mapOf("k".repeat(129) to JsonPrimitive(true)))))
    }

    @Test
    fun rejectsNormalizedSensitiveKeysAtAnyDepth() {
        listOf(
            "token",
            "access_token",
            "Refresh-Token",
            "session token",
            "SECRET",
            "password",
            "email",
            "internal_url",
            "backend-url",
            "diagnostics",
            "diagnostic",
            "path",
            "file.path",
        ).forEach { key ->
            val payload = buildJsonObject {
                put("safe", buildJsonObject { put(key, "must not pass") })
            }
            assertFalse(GatewayPayloadPolicy.isSafe(payload), key)
        }
        assertTrue(GatewayPayloadPolicy.isSafe(buildJsonObject { put("tokenizer", "safe") }))
    }

    @Test
    fun decoderRejectsPayloadsOverByteLimitEvenWhenTheirJsonShapeIsSafe() {
        val safeButOversized = buildJsonObject {
            repeat(1_000) { index -> put("field$index", "x".repeat(300)) }
        }
        val encoded = safeButOversized.toString()

        assertTrue(GatewayPayloadPolicy.isSafe(safeButOversized))
        assertTrue(encoded.encodeToByteArray().size > GatewayPayloadPolicy.MAX_BYTES)
        assertEquals(
            GatewayProtocolMessage.InvalidPayload(null),
            GatewayProtocolDecoder(kotlinx.serialization.json.Json).decode(encoded).single(),
        )
    }

    private fun nestedArrays(depth: Int): kotlinx.serialization.json.JsonElement {
        var value: kotlinx.serialization.json.JsonElement = JsonPrimitive(true)
        repeat(depth) { value = JsonArray(listOf(value)) }
        return value
    }
}

package com.rdxlabs.stonks.feature.gateway.data.protocol

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object GatewayPayloadPolicy {
    const val MAX_BYTES: Int = 256 * 1024
    private const val MAX_DEPTH: Int = 12
    private const val MAX_ITEMS: Int = 2_048
    private const val MAX_STRING_LENGTH: Int = 32 * 1024

    fun isSafe(value: JsonElement, depth: Int = 0): Boolean {
        if (depth > MAX_DEPTH) return false
        return when (value) {
            is JsonPrimitive -> !value.isString || value.content.length <= MAX_STRING_LENGTH
            is kotlinx.serialization.json.JsonArray -> value.size <= MAX_ITEMS && value.all { isSafe(it, depth + 1) }
            is JsonObject -> value.size <= MAX_ITEMS && value.all { (key, child) ->
                key.length <= 128 && !isSensitive(key) && isSafe(child, depth + 1)
            }
        }
    }

    private fun isSensitive(key: String): Boolean = key.filter(Char::isLetterOrDigit).lowercase() in setOf(
        "token", "accesstoken", "refreshtoken", "sessiontoken", "secret", "password", "email",
        "internalurl", "backendurl", "diagnostics", "diagnostic", "path", "filepath",
    )
}

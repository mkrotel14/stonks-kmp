package com.rdxlabs.stonks.feature.settings.preferences.data.persistence

import com.rdxlabs.stonks.feature.settings.preferences.data.dto.StoredClientPreferencesDto
import com.rdxlabs.stonks.feature.settings.preferences.data.mapper.StoredClientPreferencesMapper
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.validation.ClientPreferencesValidator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive


internal class ClientPreferencesCodec(private val json: Json) {
    fun encode(preferences: ClientPreferences): String = json.encodeToString(
        StoredClientPreferencesDto.serializer(),
        StoredClientPreferencesMapper.toDto(preferences),
    )

    fun decode(encoded: String): DecodedClientPreferences {
        val source = json.parseToJsonElement(encoded).jsonObject
        val schemaElement = source["schemaVersion"]
        val schemaVersion = schemaElement?.jsonPrimitive?.let { primitive ->
            require(!primitive.isString) { "The preferences schema version is malformed." }
            primitive.intOrNull ?: error("The preferences schema version is malformed.")
        }
        val migrated = when (schemaVersion) {
            null, 1 -> true
            StoredClientPreferencesMapper.CURRENT_SCHEMA_VERSION -> false
            else -> error("The preferences schema version is unsupported.")
        }
        val document = if (migrated) migrateLegacy(source) else source
        val dto = json.decodeFromJsonElement(StoredClientPreferencesDto.serializer(), document)
        val preferences = StoredClientPreferencesMapper.toDomain(dto)
        require(ClientPreferencesValidator.validate(preferences).isEmpty()) { "Stored preferences are invalid." }
        return DecodedClientPreferences(preferences, migrated)
    }

    private fun migrateLegacy(source: JsonObject): JsonObject {
        val defaults = json.parseToJsonElement(encode(ClientPreferences.defaults())).jsonObject
        val migrated = defaults.toMutableMap()
        defaults.keys.asSequence()
            .filter { it != "schemaVersion" && it != "keybinds" && it != "microphoneVolume" && it != "noiseSuppressionMode" }
            .forEach { key -> source[key]?.let { migrated[key] = it } }

        migrated["microphoneVolume"] = source["microphoneVolume"]
            ?: source["outputVolume"]
                    ?: defaults.getValue("microphoneVolume")

        val legacyNoise = source["noiseSuppressionMode"]
        migrated["noiseSuppressionMode"] = if (
            legacyNoise is JsonPrimitive && legacyNoise.isString && legacyNoise.content in setOf("disabled", "rnnoise")
        ) {
            legacyNoise
        } else if (legacyNoise == null || legacyNoise is JsonPrimitive && legacyNoise.isString) {
            JsonPrimitive("rnnoise")
        } else {
            legacyNoise
        }

        source["keybinds"]?.let { storedKeybinds ->
            val mergedKeybinds = defaults.getValue("keybinds").jsonObject.toMutableMap()
            mergedKeybinds.putAll(storedKeybinds.jsonObject)
            migrated["keybinds"] = JsonObject(mergedKeybinds)
        }
        migrated["schemaVersion"] = JsonPrimitive(StoredClientPreferencesMapper.CURRENT_SCHEMA_VERSION)
        return JsonObject(migrated)
    }
}

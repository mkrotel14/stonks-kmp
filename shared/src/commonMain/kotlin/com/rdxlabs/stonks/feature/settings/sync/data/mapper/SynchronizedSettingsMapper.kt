package com.rdxlabs.stonks.feature.settings.sync.data.mapper

import com.rdxlabs.stonks.feature.settings.sync.data.dto.FetchSynchronizedSettingsRequestDto
import com.rdxlabs.stonks.feature.settings.sync.data.dto.SynchronizedSettingEntryDto
import com.rdxlabs.stonks.feature.settings.sync.domain.model.SynchronizedSettingEntry
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object SynchronizedSettingsMapper {
    fun fetchRequest(keys: Set<String>): FetchSynchronizedSettingsRequestDto =
        FetchSynchronizedSettingsRequestDto(keys.sorted())

    fun response(value: JsonObject): Map<String, SynchronizedSettingEntryDto> = value.mapValues { (_, element) ->
        val tuple = element as? JsonArray ?: throw IllegalArgumentException("Setting entry must be a tuple.")
        require(tuple.size == 2) { "Setting entry must contain timestamp and value." }
        val timestampPrimitive = tuple[0].jsonPrimitive
        if (timestampPrimitive.isString) throw IllegalArgumentException("Setting timestamp must be an integer.")
        val timestamp = timestampPrimitive.longOrNull
            ?: throw IllegalArgumentException("Setting timestamp must be an integer.")
        val valuePrimitive = tuple[1].jsonPrimitive
        if (!valuePrimitive.isString) throw IllegalArgumentException("Setting value must be a string.")
        val opaqueValue = valuePrimitive.contentOrNull
            ?: throw IllegalArgumentException("Setting value must be a string.")
        SynchronizedSettingEntryDto(timestamp, opaqueValue)
    }

    fun entry(dto: SynchronizedSettingEntryDto): SynchronizedSettingEntry =
        SynchronizedSettingEntry(dto.timestamp, dto.value)
}

package com.rdxlabs.stonks.feature.settings.sync.data.mapper

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SynchronizedSettingsMapperTest {
    @Test
    fun decodesAuthoritativeTimestampValueTuplesAndSortsFetchKeys() {
        val response = SynchronizedSettingsMapper.response(
            Json.parseToJsonElement("""{"appearance":[123,"{\"theme\":\"dark\"}"]}""") as JsonObject,
        )
        assertEquals(123, response.getValue("appearance").timestamp)
        assertEquals("{\"theme\":\"dark\"}", response.getValue("appearance").value)
        assertEquals(listOf("a", "z"), SynchronizedSettingsMapper.fetchRequest(setOf("z", "a")).keys)
    }

    @Test
    fun rejectsMalformedTupleShapesAndTypes() {
        listOf(
            """{"key":123}""",
            """{"key":[1]}""",
            """{"key":["1","value"]}""",
            """{"key":[1,2]}""",
            """{"key":[1,"value","extra"]}""",
        ).forEach { encoded ->
            assertFailsWith<IllegalArgumentException> {
                SynchronizedSettingsMapper.response(Json.parseToJsonElement(encoded) as JsonObject)
            }
        }
    }
}

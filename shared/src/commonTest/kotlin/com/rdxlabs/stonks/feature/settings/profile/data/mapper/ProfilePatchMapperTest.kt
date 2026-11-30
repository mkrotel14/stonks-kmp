package com.rdxlabs.stonks.feature.settings.profile.data.mapper

import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfilePatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.model.ResolvedProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfilePresence
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProfilePatchMapperTest {
    private val json = Json { explicitNulls = false; encodeDefaults = false }

    @Test
    fun mapsNestedStatusProfileAndExactRemoveArraySemantics() {
        val dto = ProfilePatchMapper.toDto(
            ResolvedProfileUpdate(
                displayName = ProfileFieldEdit.Set("Display"),
                pronouns = ProfileFieldEdit.Clear,
                statusText = ProfileFieldEdit.Set("Working"),
                presence = ProfileFieldEdit.Set(ProfilePresence.FOCUS),
                profileContent = ProfileFieldEdit.Clear,
                avatar = ProfileFieldEdit.Set("avatar-id"),
                background = ProfileFieldEdit.Clear,
            ),
        )
        val objectValue = json.parseToJsonElement(json.encodeToString(ProfilePatchDto.serializer(), dto)).jsonObject

        assertEquals("Display", objectValue.getValue("display_name").jsonPrimitive.content)
        assertEquals("avatar-id", objectValue.getValue("avatar").jsonPrimitive.content)
        assertEquals("Working", objectValue.getValue("status").jsonObject.getValue("text").jsonPrimitive.content)
        assertEquals("Focus", objectValue.getValue("status").jsonObject.getValue("presence").jsonPrimitive.content)
        assertFalse("profile" in objectValue)
        assertEquals(
            listOf("Pronouns", "ProfileContent", "ProfileBackground"),
            objectValue.getValue("remove").jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun unchangedFieldsAreOmittedAndEmptySetValuesRemainExplicitSets() {
        val update = ResolvedProfileUpdate(
            ProfileFieldEdit.Unchanged,
            ProfileFieldEdit.Unchanged,
            ProfileFieldEdit.Set(""),
            ProfileFieldEdit.Unchanged,
            ProfileFieldEdit.Set(""),
            ProfileFieldEdit.Unchanged,
            ProfileFieldEdit.Unchanged,
        )
        val objectValue = json.parseToJsonElement(
            json.encodeToString(ProfilePatchDto.serializer(), ProfilePatchMapper.toDto(update)),
        ).jsonObject
        assertEquals("", objectValue.getValue("status").jsonObject.getValue("text").jsonPrimitive.content)
        assertEquals("", objectValue.getValue("profile").jsonObject.getValue("content").jsonPrimitive.content)
        assertFalse("display_name" in objectValue)
        assertFalse("remove" in objectValue)
        assertTrue("status" in objectValue && "profile" in objectValue)
    }
}

package com.rdxlabs.stonks.feature.settings.profile.data.mapper

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileAssetDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDetailsDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileStatusDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileUserDto
import com.rdxlabs.stonks.feature.settings.profile.data.model.RemoteProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfilePresence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ProfileResponseMapperTest {
    @Test
    fun mapsEveryVerifiedPresenceAndBothAssets() {
        val values = mapOf(
            "Online" to ProfilePresence.ONLINE,
            "Idle" to ProfilePresence.IDLE,
            "Focus" to ProfilePresence.FOCUS,
            "Busy" to ProfilePresence.BUSY,
            "Invisible" to ProfilePresence.INVISIBLE,
        )
        values.forEach { (wire, expected) ->
            val snapshot = ProfileResponseMapper.toDomain(remote(wire))
            assertEquals(expected, snapshot.presence)
            assertEquals("avatar", snapshot.avatar?.id)
            assertEquals("avatars", snapshot.avatar?.tag)
            assertEquals("background", snapshot.background?.id)
            assertEquals("About", snapshot.profileContent)
        }
    }

    @Test
    fun rejectsUnknownPresenceInsteadOfSilentlyAcceptingIt() {
        val failure = assertFailsWith<DataException> { ProfileResponseMapper.toDomain(remote("Away")) }
        assertEquals(AppErrorCode.SERVER_FAILURE, failure.error.code)
    }

    private fun remote(presence: String) = RemoteProfileSnapshot(
        ProfileUserDto(
            id = "user",
            username = "name",
            displayName = "Display",
            pronouns = "they/them",
            avatar = ProfileAssetDto("avatar", "avatars", "image/png"),
            status = ProfileStatusDto("Hello", presence),
        ),
        ProfileDetailsDto("About", ProfileAssetDto("background", "backgrounds", "image/jpeg")),
    )
}

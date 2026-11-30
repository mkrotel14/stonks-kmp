package com.rdxlabs.stonks.feature.settings.profile.domain.validation

import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageSource
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfilePresence
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProfileValidatorTest {
    @Test
    fun acceptsEveryVerifiedBoundaryAndPresenceValue() {
        ProfilePresence.entries.forEach { presence ->
            val update = ProfileUpdate(
                displayName = ProfileFieldEdit.Set("x".repeat(ProfileLimits.DISPLAY_NAME_MIN_LENGTH)),
                pronouns = ProfileFieldEdit.Set("x".repeat(ProfileLimits.PRONOUNS_MAX_LENGTH)),
                statusText = ProfileFieldEdit.Set("x".repeat(ProfileLimits.STATUS_TEXT_MAX_LENGTH)),
                presence = ProfileFieldEdit.Set(presence),
                profileContent = ProfileFieldEdit.Set("x".repeat(ProfileLimits.PROFILE_CONTENT_MAX_LENGTH)),
                avatar = ProfileImageEdit.Upload(TestImageSource(ProfileLimits.AVATAR_IMAGE_MAX_BYTES)),
                background = ProfileImageEdit.Upload(TestImageSource(ProfileLimits.BACKGROUND_IMAGE_MAX_BYTES)),
            )
            assertTrue(ProfileValidator.validate(update).isEmpty(), presence.name)
        }
        assertTrue(ProfileValidator.validateTarget("@me").isEmpty())
        assertTrue(ProfileValidator.validateTarget("x".repeat(ProfileLimits.TARGET_MAX_LENGTH)).isEmpty())
    }

    @Test
    fun reportsEveryInvalidEditableFieldWithoutShortCircuiting() {
        val issues = ProfileValidator.validate(
            ProfileUpdate(
                displayName = ProfileFieldEdit.Set("a\n"),
                pronouns = ProfileFieldEdit.Set(""),
                statusText = ProfileFieldEdit.Set("x".repeat(ProfileLimits.STATUS_TEXT_MAX_LENGTH + 1)),
                profileContent = ProfileFieldEdit.Set("x".repeat(ProfileLimits.PROFILE_CONTENT_MAX_LENGTH + 1)),
                avatar = ProfileImageEdit.Upload(TestImageSource(0, contentType = "text/plain", fileName = "\n")),
                background = ProfileImageEdit.Upload(TestImageSource(ProfileLimits.BACKGROUND_IMAGE_MAX_BYTES + 1)),
            ),
        )
        assertEquals(
            setOf("displayName", "pronouns", "statusText", "profileContent", "avatar", "background"),
            issues.map { it.field }.toSet()
        )
        assertTrue(issues.size >= 8)
    }

    @Test
    fun enforcesAuthoritativeAutumnLimitsPerImageKind() {
        val valid = ProfileValidator.validate(
            ProfileUpdate(
                avatar = ProfileImageEdit.Upload(TestImageSource(4_000_000)),
                background = ProfileImageEdit.Upload(TestImageSource(6_000_000)),
            ),
        )
        assertTrue(valid.isEmpty())

        val invalid = ProfileValidator.validate(
            ProfileUpdate(
                avatar = ProfileImageEdit.Upload(TestImageSource(4_000_001)),
                background = ProfileImageEdit.Upload(TestImageSource(6_000_001)),
            ),
        )
        assertEquals(setOf("avatar", "background"), invalid.map { it.field }.toSet())
    }

    @Test
    fun unchangedClearAndServerSupportedEmptyStatusAndContentAreValid() {
        assertTrue(ProfileValidator.validate(ProfileUpdate()).isEmpty())
        assertTrue(
            ProfileValidator.validate(
                ProfileUpdate(
                    displayName = ProfileFieldEdit.Clear,
                    pronouns = ProfileFieldEdit.Clear,
                    statusText = ProfileFieldEdit.Set(""),
                    profileContent = ProfileFieldEdit.Set(""),
                    avatar = ProfileImageEdit.Clear,
                    background = ProfileImageEdit.Clear,
                ),
            ).isEmpty(),
        )
    }

    @Test
    fun validatesTargetWhitespaceLengthSlashAndControlCharacters() {
        listOf("", " target", "target ", "a/b", "a\nb", "x".repeat(ProfileLimits.TARGET_MAX_LENGTH + 1)).forEach {
            assertTrue(ProfileValidator.validateTarget(it).isNotEmpty(), it)
        }
    }

    private class TestImageSource(
        override val size: Long,
        override val contentType: String = "image/png",
        override val fileName: String = "image.png",
    ) : ProfileImageSource {
        override suspend fun read(destination: ByteArray, offset: Int, length: Int): Int = -1
        override suspend fun close() = Unit
    }
}

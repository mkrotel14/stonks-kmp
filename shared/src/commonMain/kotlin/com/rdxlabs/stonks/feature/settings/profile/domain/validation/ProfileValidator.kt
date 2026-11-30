package com.rdxlabs.stonks.feature.settings.profile.domain.validation

import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageKind
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageSource
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate

public object ProfileValidator {
    public fun validateTarget(target: String): List<ProfileValidationIssue> = buildList {
        if (target.isBlank()) add(issue("target", "A profile target is required."))
        if (target != target.trim()) add(issue("target", "The profile target must not have surrounding whitespace."))
        if (target.length > ProfileLimits.TARGET_MAX_LENGTH) {
            add(issue("target", "The profile target must be at most ${ProfileLimits.TARGET_MAX_LENGTH} characters."))
        }
        if (target.any { it == '/' || it.isISOControl() }) {
            add(issue("target", "The profile target contains an invalid character."))
        }
    }

    public fun validate(update: ProfileUpdate): List<ProfileValidationIssue> = buildList {
        validateText(
            update.displayName,
            "displayName",
            ProfileLimits.DISPLAY_NAME_MIN_LENGTH,
            ProfileLimits.DISPLAY_NAME_MAX_LENGTH,
            allowEmpty = false,
        )
        val displayName = (update.displayName as? ProfileFieldEdit.Set)?.value
        if (displayName != null && displayName.any { it == '\u200B' || it == '\n' || it == '\r' }) {
            add(issue("displayName", "The display name contains an invalid character."))
        }
        validateText(
            update.pronouns,
            "pronouns",
            ProfileLimits.PRONOUNS_MIN_LENGTH,
            ProfileLimits.PRONOUNS_MAX_LENGTH,
            allowEmpty = false,
        )
        validateText(update.statusText, "statusText", 0, ProfileLimits.STATUS_TEXT_MAX_LENGTH, allowEmpty = true)
        validateText(
            update.profileContent,
            "profileContent",
            0,
            ProfileLimits.PROFILE_CONTENT_MAX_LENGTH,
            allowEmpty = true
        )
        validateImageEdit(update.avatar, ProfileImageKind.AVATAR, "avatar")
        validateImageEdit(update.background, ProfileImageKind.BACKGROUND, "background")
    }

    public fun validateImage(
        source: ProfileImageSource,
        kind: ProfileImageKind,
        field: String = "image",
    ): List<ProfileValidationIssue> = buildList {
        if (source.fileName.isBlank()) add(issue(field, "An image file name is required."))
        if (source.fileName.any { it == '\r' || it == '\n' || it.isISOControl() }) {
            add(issue(field, "The image file name contains an invalid character."))
        }
        val mediaType = source.contentType.substringBefore(';').trim()
        if (!IMAGE_CONTENT_TYPE.matches(mediaType) || source.contentType.any(Char::isISOControl)) {
            add(issue(field, "The file must have a valid image/* content type."))
        }
        if (source.size <= 0L) add(issue(field, "The image must not be empty."))
        val maximumBytes = ProfileLimits.imageMaxBytes(kind)
        if (source.size > maximumBytes) {
            add(issue(field, "The image must be at most $maximumBytes bytes."))
        }
    }

    private fun MutableList<ProfileValidationIssue>.validateImageEdit(
        edit: ProfileImageEdit,
        kind: ProfileImageKind,
        field: String,
    ) {
        if (edit is ProfileImageEdit.Upload) addAll(validateImage(edit.source, kind, field))
    }

    private fun MutableList<ProfileValidationIssue>.validateText(
        edit: ProfileFieldEdit<String>,
        field: String,
        minimum: Int,
        maximum: Int,
        allowEmpty: Boolean,
    ) {
        val value = (edit as? ProfileFieldEdit.Set)?.value ?: return
        if ((!allowEmpty && value.length < minimum) || value.length > maximum) {
            val range = if (minimum == 0) "at most $maximum" else "between $minimum and $maximum"
            add(issue(field, "The value must be $range characters."))
        }
    }

    private fun issue(field: String, message: String): ProfileValidationIssue = ProfileValidationIssue(field, message)

    private val IMAGE_CONTENT_TYPE: Regex = Regex("image/[A-Za-z0-9!#$&^_.+\\-]+", RegexOption.IGNORE_CASE)
}

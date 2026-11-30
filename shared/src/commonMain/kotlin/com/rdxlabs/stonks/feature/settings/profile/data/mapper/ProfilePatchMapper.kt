package com.rdxlabs.stonks.feature.settings.profile.data.mapper

import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDataPatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfilePatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileRemoveFieldDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileStatusPatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.model.ResolvedProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfilePresence

internal object ProfilePatchMapper {
    fun toDto(update: ResolvedProfileUpdate): ProfilePatchDto {
        val remove = buildList {
            addClear(update.displayName, ProfileRemoveFieldDto.DISPLAY_NAME)
            addClear(update.pronouns, ProfileRemoveFieldDto.PRONOUNS)
            addClear(update.avatar, ProfileRemoveFieldDto.AVATAR)
            addClear(update.statusText, ProfileRemoveFieldDto.STATUS_TEXT)
            addClear(update.presence, ProfileRemoveFieldDto.STATUS_PRESENCE)
            addClear(update.profileContent, ProfileRemoveFieldDto.PROFILE_CONTENT)
            addClear(update.background, ProfileRemoveFieldDto.PROFILE_BACKGROUND)
        }
        val statusText = update.statusText.setValue()
        val presence = update.presence.setValue()?.wireValue
        val content = update.profileContent.setValue()
        val background = update.background.setValue()
        return ProfilePatchDto(
            displayName = update.displayName.setValue(),
            pronouns = update.pronouns.setValue(),
            avatar = update.avatar.setValue(),
            status = if (statusText != null || presence != null) ProfileStatusPatchDto(statusText, presence) else null,
            profile = if (content != null || background != null) ProfileDataPatchDto(content, background) else null,
            remove = remove,
        )
    }

    private fun MutableList<ProfileRemoveFieldDto>.addClear(
        edit: ProfileFieldEdit<*>,
        field: ProfileRemoveFieldDto,
    ) {
        if (edit === ProfileFieldEdit.Clear) add(field)
    }

    private fun <T> ProfileFieldEdit<T>.setValue(): T? = (this as? ProfileFieldEdit.Set)?.value

    private val ProfilePresence.wireValue: String
        get() = when (this) {
            ProfilePresence.ONLINE -> "Online"
            ProfilePresence.IDLE -> "Idle"
            ProfilePresence.FOCUS -> "Focus"
            ProfilePresence.BUSY -> "Busy"
            ProfilePresence.INVISIBLE -> "Invisible"
        }
}

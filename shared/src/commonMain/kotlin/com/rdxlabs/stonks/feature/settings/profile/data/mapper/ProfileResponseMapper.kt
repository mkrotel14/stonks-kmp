package com.rdxlabs.stonks.feature.settings.profile.data.mapper

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileAssetDto
import com.rdxlabs.stonks.feature.settings.profile.data.model.RemoteProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileAsset
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfilePresence
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileSnapshot

internal object ProfileResponseMapper {
    fun toDomain(remote: RemoteProfileSnapshot): ProfileSnapshot = ProfileSnapshot(
        id = remote.user.id,
        username = remote.user.username,
        displayName = remote.user.displayName,
        pronouns = remote.user.pronouns,
        avatar = remote.user.avatar?.let(::asset),
        statusText = remote.user.status?.text,
        presence = remote.user.status?.presence?.let(::presence),
        profileContent = remote.profile.content,
        background = remote.profile.background?.let(::asset),
    )

    private fun asset(dto: ProfileAssetDto): ProfileAsset = ProfileAsset(dto.id, dto.tag, dto.contentType)

    private fun presence(value: String): ProfilePresence = when (value) {
        "Online" -> ProfilePresence.ONLINE
        "Idle" -> ProfilePresence.IDLE
        "Focus" -> ProfilePresence.FOCUS
        "Busy" -> ProfilePresence.BUSY
        "Invisible" -> ProfilePresence.INVISIBLE
        else -> throw DataException(
            AppError(AppErrorCode.SERVER_FAILURE, "The server returned an invalid profile presence.", false),
        )
    }
}

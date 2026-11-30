package com.rdxlabs.stonks.feature.settings.profile.data.source

import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDetailsDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfilePatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileUserDto

internal interface ProfileRemoteDataSource {
    suspend fun fetchUser(apiUrl: String, token: String, target: String): ProfileUserDto

    suspend fun fetchProfile(apiUrl: String, token: String, target: String): ProfileDetailsDto

    suspend fun patchProfile(
        apiUrl: String,
        token: String,
        target: String,
        patch: ProfilePatchDto,
    ): ProfileUserDto

    suspend fun uploadImage(
        autumnUrl: String,
        token: String,
        tag: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
    ): String
}

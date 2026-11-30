package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDetailsDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfilePatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileStatusDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileUserDto
import com.rdxlabs.stonks.feature.settings.profile.data.source.ProfileRemoteDataSource

internal class FakeProfileRemoteDataSource : ProfileRemoteDataSource {
    var user = ProfileUserDto("user-id", "User", status = ProfileStatusDto("Hello", "Online"))
    var profile = ProfileDetailsDto(content = "About")
    var failure: Throwable? = null
    var patchFailure: Throwable? = null
    var uploadFailureAt: Int? = null
    var failureForUpload: Throwable = IllegalStateException("upload failed")
    var patch: ProfilePatchDto? = null
    val events = mutableListOf<String>()
    val uploadedBytes = mutableListOf<ByteArray>()
    private var uploadCount = 0

    override suspend fun fetchUser(apiUrl: String, token: String, target: String): ProfileUserDto {
        events += "fetch-user:$target:$token"
        failure?.let { throw it }
        return user
    }

    override suspend fun fetchProfile(apiUrl: String, token: String, target: String): ProfileDetailsDto {
        events += "fetch-profile:$target:$token"
        failure?.let { throw it }
        return profile
    }

    override suspend fun patchProfile(
        apiUrl: String,
        token: String,
        target: String,
        patch: ProfilePatchDto,
    ): ProfileUserDto {
        events += "patch:$target:$token"
        this.patch = patch
        patchFailure?.let { throw it }
        return user
    }

    override suspend fun uploadImage(
        autumnUrl: String,
        token: String,
        tag: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
    ): String {
        uploadCount++
        events += "upload:$tag:$token"
        uploadedBytes += bytes
        if (uploadFailureAt == uploadCount) throw failureForUpload
        return "$tag-id"
    }
}

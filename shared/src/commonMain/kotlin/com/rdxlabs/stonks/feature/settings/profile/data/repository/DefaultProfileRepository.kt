package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.profile.data.mapper.ProfilePatchMapper
import com.rdxlabs.stonks.feature.settings.profile.data.mapper.ProfileResponseMapper
import com.rdxlabs.stonks.feature.settings.profile.data.model.RemoteProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.data.model.ResolvedProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.data.source.ProfileAuthorizationFailure
import com.rdxlabs.stonks.feature.settings.profile.data.source.ProfileHttpException
import com.rdxlabs.stonks.feature.settings.profile.data.source.ProfileRemoteDataSource
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageKind
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageSource
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdateReceipt
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUploadProgress
import com.rdxlabs.stonks.feature.settings.profile.domain.repository.ProfileRepository
import com.rdxlabs.stonks.feature.settings.profile.domain.validation.ProfileLimits
import com.rdxlabs.stonks.feature.settings.profile.domain.validation.ProfileValidationIssue
import com.rdxlabs.stonks.feature.settings.profile.domain.validation.ProfileValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class DefaultProfileRepository(
    private val remoteDataSource: ProfileRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : ProfileRepository {
    override suspend fun fetchProfile(deployment: Deployment, target: String): OperationResult<ProfileSnapshot> =
        operation {
            validate(ProfileValidator.validateTarget(target))
            authenticated(deployment) { token -> fetchSnapshot(deployment, token, target) }
        }

    override suspend fun updateProfile(
        deployment: Deployment,
        target: String,
        update: ProfileUpdate,
        progress: ProfileUploadProgress,
    ): OperationResult<ProfileUpdateReceipt> = operation {
        val sources = imageSources(update)
        withSourceCleanup(sources) {
            val issues = buildList {
                addAll(ProfileValidator.validateTarget(target))
                addAll(ProfileValidator.validate(update))
                val avatarSource = (update.avatar as? ProfileImageEdit.Upload)?.source
                val backgroundSource = (update.background as? ProfileImageEdit.Upload)?.source
                if (avatarSource != null && avatarSource === backgroundSource) {
                    add(
                        ProfileValidationIssue(
                            "images",
                            "Avatar and background uploads require separate image sources."
                        )
                    )
                }
            }
            validate(issues)
            authenticated(deployment) { token ->
                saveAuthenticated(deployment, token, target, update, progress)
            }
        }
    }

    private suspend fun saveAuthenticated(
        deployment: Deployment,
        token: String,
        target: String,
        update: ProfileUpdate,
        progress: ProfileUploadProgress,
    ): ProfileUpdateReceipt {
        val uploaded = linkedSetOf<ProfileImageKind>()
        var uploadStarted = false
        var patchCompleted = false
        try {
            val avatar = resolveImage(
                deployment,
                token,
                update.avatar,
                ProfileImageKind.AVATAR,
                progress,
                recordUploadStarted = { uploadStarted = true },
                recordUploadCompleted = { uploaded += ProfileImageKind.AVATAR },
            )
            val background = resolveImage(
                deployment,
                token,
                update.background,
                ProfileImageKind.BACKGROUND,
                progress,
                recordUploadStarted = { uploadStarted = true },
                recordUploadCompleted = { uploaded += ProfileImageKind.BACKGROUND },
            )
            val resolved = ResolvedProfileUpdate(
                update.displayName,
                update.pronouns,
                update.statusText,
                update.presence,
                update.profileContent,
                avatar,
                background,
            )
            if (isNoOp(resolved)) {
                return ProfileUpdateReceipt(fetchSnapshot(deployment, token, target), uploaded)
            }
            val user = remoteDataSource.patchProfile(
                deployment.endpoints.api,
                token,
                target,
                ProfilePatchMapper.toDto(resolved),
            )
            patchCompleted = true
            val profile = remoteDataSource.fetchProfile(deployment.endpoints.api, token, target)
            return ProfileUpdateReceipt(ProfileResponseMapper.toDomain(RemoteProfileSnapshot(user, profile)), uploaded)
        } catch (error: ProfileHttpException) {
            if (!uploadStarted && !patchCompleted) throw error
            throw ProfileHttpException(
                nonAtomicError(error.error, patchCompleted),
                error.authorizationFailure,
            )
        } catch (error: DataException) {
            if (!uploadStarted && !patchCompleted) throw error
            throw DataException(nonAtomicError(error.error, patchCompleted))
        }
    }

    private suspend fun resolveImage(
        deployment: Deployment,
        token: String,
        edit: ProfileImageEdit,
        kind: ProfileImageKind,
        progress: ProfileUploadProgress,
        recordUploadStarted: () -> Unit,
        recordUploadCompleted: () -> Unit,
    ): ProfileFieldEdit<String> = when (edit) {
        ProfileImageEdit.Unchanged -> ProfileFieldEdit.Unchanged
        ProfileImageEdit.Clear -> ProfileFieldEdit.Clear
        is ProfileImageEdit.Upload -> {
            val autumn = deployment.endpoints.autumn ?: throw DataException(
                AppError(AppErrorCode.SERVER_FAILURE, "This deployment does not provide image uploads.", false),
            )
            val bytes = readExactly(edit.source, kind, progress)
            recordUploadStarted()
            val id = remoteDataSource.uploadImage(
                autumn,
                token,
                kind.tag,
                edit.source.fileName,
                edit.source.contentType,
                bytes,
            )
            recordUploadCompleted()
            ProfileFieldEdit.Set(id)
        }
    }

    private suspend fun readExactly(
        source: ProfileImageSource,
        kind: ProfileImageKind,
        progress: ProfileUploadProgress,
    ): ByteArray {
        val maximumBytes = ProfileLimits.imageMaxBytes(kind)
        if (source.size <= 0L || source.size > maximumBytes) {
            throw DataException(
                AppError(
                    AppErrorCode.INVALID_INPUT,
                    "The ${kind.name.lowercase()} image must contain 1 to $maximumBytes bytes.",
                    false,
                ),
            )
        }
        val bytes = ByteArray(source.size.toInt())
        var offset = 0
        progress.onProgress(kind, 0L, source.size)
        while (offset < bytes.size) {
            val count = source.read(bytes, offset, bytes.size - offset)
            if (count <= 0 || count > bytes.size - offset) invalidSourceSize(source.size)
            offset += count
            progress.onProgress(kind, offset.toLong(), source.size)
        }
        val trailing = ByteArray(1)
        if (source.read(trailing, 0, 1) != -1) invalidSourceSize(source.size)
        return bytes
    }

    private suspend fun fetchSnapshot(deployment: Deployment, token: String, target: String): ProfileSnapshot {
        val user = remoteDataSource.fetchUser(deployment.endpoints.api, token, target)
        val profile = remoteDataSource.fetchProfile(deployment.endpoints.api, token, target)
        return ProfileResponseMapper.toDomain(RemoteProfileSnapshot(user, profile))
    }

    private suspend fun <T> authenticated(deployment: Deployment, block: suspend (String) -> T): T {
        val credential = try {
            sessionStore.read(deployment.endpoints.api)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(
                AppError(
                    AppErrorCode.STORAGE_FAILURE,
                    "Could not access secure session storage.",
                    true
                )
            )
        } ?: throw DataException(AppError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.", false))
        try {
            return block(credential.token)
        } catch (error: ProfileHttpException) {
            if (error.authorizationFailure == ProfileAuthorizationFailure.INVALID_SESSION) {
                try {
                    sessionStore.remove(deployment.endpoints.api)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                    throw DataException(
                        AppError(AppErrorCode.STORAGE_FAILURE, "Could not clear the rejected secure session.", true),
                    )
                }
            }
            throw DataException(error.error)
        }
    }

    private suspend fun <T> withSourceCleanup(
        sources: List<ProfileImageSource>,
        block: suspend () -> T,
    ): T {
        var primaryFailure: Throwable? = null
        try {
            return block()
        } catch (error: Throwable) {
            primaryFailure = error
            throw error
        } finally {
            val cleanupFailure = closeSources(sources)
            if (primaryFailure == null && cleanupFailure != null) throw cleanupFailure
        }
    }

    private suspend fun closeSources(sources: List<ProfileImageSource>): Throwable? = withContext(NonCancellable) {
        var firstFailure: Throwable? = null
        sources.forEach { source ->
            try {
                source.close()
            } catch (error: Throwable) {
                if (firstFailure == null) firstFailure = error
            }
        }
        firstFailure
    }

    private fun imageSources(update: ProfileUpdate): List<ProfileImageSource> = buildList {
        (update.avatar as? ProfileImageEdit.Upload)?.let { add(it.source) }
        (update.background as? ProfileImageEdit.Upload)?.let { source ->
            if (none { it === source.source }) add(source.source)
        }
    }

    private fun isNoOp(update: ResolvedProfileUpdate): Boolean =
        update.displayName === ProfileFieldEdit.Unchanged &&
                update.pronouns === ProfileFieldEdit.Unchanged &&
                update.statusText === ProfileFieldEdit.Unchanged &&
                update.presence === ProfileFieldEdit.Unchanged &&
                update.profileContent === ProfileFieldEdit.Unchanged &&
                update.avatar === ProfileFieldEdit.Unchanged &&
                update.background === ProfileFieldEdit.Unchanged

    private fun validate(issues: List<ProfileValidationIssue>) {
        if (issues.isEmpty()) return
        throw DataException(
            AppError(AppErrorCode.INVALID_INPUT, issues.joinToString(" ") { "${it.field}: ${it.message}" }, false),
        )
    }

    private fun invalidSourceSize(expected: Long): Nothing = throw DataException(
        AppError(AppErrorCode.INVALID_INPUT, "The image source did not provide exactly $expected bytes.", false),
    )

    private fun nonAtomicError(error: AppError, patchCompleted: Boolean): AppError {
        val detail = if (patchCompleted) {
            "The profile PATCH succeeded, but its refreshed profile could not be loaded."
        } else {
            "At least one Autumn upload was attempted before the profile PATCH failed. Uploaded files may remain unused."
        }
        return AppError(error.code, "$detail ${error.message}", error.retryable)
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (_: Throwable) {
        OperationResult.Failure(AppError(AppErrorCode.UNKNOWN, "The profile operation failed unexpectedly.", true))
    }

    private val ProfileImageKind.tag: String
        get() = when (this) {
            ProfileImageKind.AVATAR -> "avatars"
            ProfileImageKind.BACKGROUND -> "backgrounds"
        }
}

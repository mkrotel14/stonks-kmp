package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.profile.data.source.ProfileAuthorizationFailure
import com.rdxlabs.stonks.feature.settings.profile.data.source.ProfileHttpException
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageKind
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUploadProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefaultProfileRepositoryTest {
    private val deployment = ProfileRepositoryFixtures.deployment()

    @Test
    fun fetchesAndMapsACompleteAuthenticatedSnapshot() = runTest {
        val remote = FakeProfileRemoteDataSource()
        val repository = DefaultProfileRepository(remote, FakeProfileSessionStore())

        val result = repository.fetchProfile(deployment, "user-id")

        val snapshot = assertIs<OperationResult.Success<*>>(result).value
        assertEquals(
            "user-id",
            assertIs<com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileSnapshot>(snapshot).id
        )
        assertEquals("About", snapshot.profileContent)
        assertEquals(listOf("fetch-user:user-id:token", "fetch-profile:user-id:token"), remote.events)
    }

    @Test
    fun missingAndRejectedSessionsAreSecurelyHandledAndRejectedCredentialsAreRemoved() = runTest {
        val missing = FakeProfileSessionStore(null)
        val missingResult =
            DefaultProfileRepository(FakeProfileRemoteDataSource(), missing).fetchProfile(deployment, "user")
        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(missingResult).error.code)

        val rejected = FakeProfileSessionStore()
        val remote = FakeProfileRemoteDataSource().apply {
            failure = ProfileHttpException(
                AppError(AppErrorCode.UNAUTHORIZED, "rejected", false),
                ProfileAuthorizationFailure.INVALID_SESSION,
            )
        }
        val rejectedResult = DefaultProfileRepository(remote, rejected).fetchProfile(deployment, "user")
        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(rejectedResult).error.code)
        assertEquals(1, rejected.removes)
        assertNull(rejected.credential)

        val forbidden = FakeProfileSessionStore()
        val forbiddenRemote = FakeProfileRemoteDataSource().apply {
            failure = ProfileHttpException(
                AppError(AppErrorCode.UNAUTHORIZED, "forbidden", false),
                ProfileAuthorizationFailure.PERMISSION_DENIED,
            )
        }
        val forbiddenResult = DefaultProfileRepository(forbiddenRemote, forbidden).fetchProfile(deployment, "user")
        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(forbiddenResult).error.code)
        assertEquals(0, forbidden.removes)
        assertEquals("token", forbidden.credential?.token)
    }

    @Test
    fun uploadsAvatarThenBackgroundBeforePatchWithExactReadsProgressAndTags() = runTest {
        val remote = FakeProfileRemoteDataSource()
        val avatar = FakeProfileImageSource(6, mutableListOf("ab".encodeToByteArray(), "cdef".encodeToByteArray()))
        val background = FakeProfileImageSource.bytes("background")
        val progress = mutableListOf<Triple<ProfileImageKind, Long, Long>>()
        val result = DefaultProfileRepository(remote, FakeProfileSessionStore()).updateProfile(
            deployment,
            "@me",
            ProfileUpdate(
                displayName = ProfileFieldEdit.Set("Display"),
                avatar = ProfileImageEdit.Upload(avatar),
                background = ProfileImageEdit.Upload(background),
            ),
            ProfileUploadProgress { kind, read, total -> progress += Triple(kind, read, total) },
        )

        val receipt = assertIs<OperationResult.Success<*>>(result).value
        assertTrue(assertIs<com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdateReceipt>(receipt).uploadsCommittedBeforePatch)
        assertEquals(setOf(ProfileImageKind.AVATAR, ProfileImageKind.BACKGROUND), receipt.uploadedImages)
        assertEquals(
            listOf("upload:avatars:token", "upload:backgrounds:token", "patch:@me:token", "fetch-profile:@me:token"),
            remote.events,
        )
        assertContentEquals("abcdef".encodeToByteArray(), remote.uploadedBytes[0])
        assertEquals(listOf(6, 4, 1), avatar.requestedLengths)
        assertEquals(listOf(0L, 2L, 6L), progress.filter { it.first == ProfileImageKind.AVATAR }.map { it.second })
        assertEquals("avatars-id", remote.patch?.avatar)
        assertEquals("backgrounds-id", remote.patch?.profile?.background)
        assertEquals(1, avatar.closeCount)
        assertEquals(1, background.closeCount)
    }

    @Test
    fun rejectsEarlyEofExtraBytesAndZeroLengthReadsAndAlwaysCloses() = runTest {
        val sources = listOf(
            FakeProfileImageSource(3, mutableListOf("ab".encodeToByteArray())),
            FakeProfileImageSource(2, mutableListOf("ab".encodeToByteArray(), "c".encodeToByteArray())),
            FakeProfileImageSource(2, mutableListOf(byteArrayOf())),
        )
        sources.forEach { source ->
            val remote = FakeProfileRemoteDataSource()
            val result = DefaultProfileRepository(remote, FakeProfileSessionStore()).updateProfile(
                deployment,
                "@me",
                ProfileUpdate(avatar = ProfileImageEdit.Upload(source)),
            )
            assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(result).error.code)
            assertEquals(1, source.closeCount)
            assertTrue(remote.events.isEmpty())
        }
    }

    @Test
    fun kindSpecificSizeLimitsRejectBeforeReadSessionLookupOrUpload() = runTest {
        val cases = listOf(
            ProfileImageKind.AVATAR to FakeProfileImageSource(4_000_001, mutableListOf()),
            ProfileImageKind.BACKGROUND to FakeProfileImageSource(6_000_001, mutableListOf()),
        )
        cases.forEach { (kind, source) ->
            val store = FakeProfileSessionStore()
            val remote = FakeProfileRemoteDataSource()
            val update = when (kind) {
                ProfileImageKind.AVATAR -> ProfileUpdate(avatar = ProfileImageEdit.Upload(source))
                ProfileImageKind.BACKGROUND -> ProfileUpdate(background = ProfileImageEdit.Upload(source))
            }

            val result = DefaultProfileRepository(remote, store).updateProfile(deployment, "@me", update)

            assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(result).error.code)
            assertTrue(source.requestedLengths.isEmpty())
            assertEquals(1, source.closeCount)
            assertEquals(0, store.reads)
            assertTrue(remote.events.isEmpty())
        }
    }

    @Test
    fun validationClosesEverySourceBeforeSessionOrNetworkAccess() = runTest {
        val avatar = FakeProfileImageSource(0, mutableListOf())
        val background = FakeProfileImageSource(6_000_001, mutableListOf())
        val store = FakeProfileSessionStore()
        val remote = FakeProfileRemoteDataSource()
        val result = DefaultProfileRepository(remote, store).updateProfile(
            deployment,
            "bad/target",
            ProfileUpdate(
                displayName = ProfileFieldEdit.Set("x"),
                avatar = ProfileImageEdit.Upload(avatar),
                background = ProfileImageEdit.Upload(background),
            ),
        )
        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(result).error.code)
        assertEquals(0, store.reads)
        assertEquals(1, avatar.closeCount)
        assertEquals(1, background.closeCount)
        assertTrue(remote.events.isEmpty())
    }

    @Test
    fun reportsNonAtomicFailureAfterAnUploadAndDoesNotPatch() = runTest {
        val remote = FakeProfileRemoteDataSource().apply {
            uploadFailureAt = 2
            failureForUpload = DataException(AppError(AppErrorCode.SERVER_FAILURE, "upload failed", true))
        }
        val avatar = FakeProfileImageSource.bytes("avatar")
        val background = FakeProfileImageSource.bytes("background")
        val result = DefaultProfileRepository(remote, FakeProfileSessionStore()).updateProfile(
            deployment,
            "@me",
            ProfileUpdate(
                avatar = ProfileImageEdit.Upload(avatar),
                background = ProfileImageEdit.Upload(background),
            ),
        )
        val failure = assertIs<OperationResult.Failure>(result)
        assertTrue("may remain unused" in failure.error.message)
        assertTrue(remote.events.none { it.startsWith("patch:") })
        assertEquals(1, avatar.closeCount)
        assertEquals(1, background.closeCount)
    }

    @Test
    fun unauthorizedPatchAfterUploadCleansSessionAndExplainsNonAtomicState() = runTest {
        val remote = FakeProfileRemoteDataSource().apply {
            patchFailure = ProfileHttpException(
                AppError(AppErrorCode.UNAUTHORIZED, "expired", false),
                ProfileAuthorizationFailure.INVALID_SESSION,
            )
        }
        val store = FakeProfileSessionStore()
        val image = FakeProfileImageSource.bytes("avatar")
        val result = DefaultProfileRepository(remote, store).updateProfile(
            deployment,
            "@me",
            ProfileUpdate(avatar = ProfileImageEdit.Upload(image)),
        )
        val failure = assertIs<OperationResult.Failure>(result)
        assertEquals(AppErrorCode.UNAUTHORIZED, failure.error.code)
        assertTrue("Autumn upload" in failure.error.message)
        assertEquals(1, store.removes)
        assertEquals(1, image.closeCount)
    }

    @Test
    fun closeCancellationAfterSuccessfulWorkPropagatesAndAllSourcesAreClosed() = runTest {
        val avatar = FakeProfileImageSource(
            size = 1,
            chunks = mutableListOf("a".encodeToByteArray()),
            closeFailure = CancellationException("close cancelled"),
        )
        val background = FakeProfileImageSource.bytes("b")
        val repository = DefaultProfileRepository(FakeProfileRemoteDataSource(), FakeProfileSessionStore())

        assertFailsWith<CancellationException> {
            repository.updateProfile(
                deployment,
                "@me",
                ProfileUpdate(
                    avatar = ProfileImageEdit.Upload(avatar),
                    background = ProfileImageEdit.Upload(background),
                ),
            )
        }
        assertEquals(1, avatar.closeCount)
        assertEquals(1, background.closeCount)
    }

    @Test
    fun cleanupFailureDoesNotMaskPrimaryFailureAndEverySourceIsStillClosed() = runTest {
        val avatar = FakeProfileImageSource(
            size = 1,
            chunks = mutableListOf("a".encodeToByteArray()),
            closeFailure = CancellationException("close cancelled"),
        )
        val background = FakeProfileImageSource(
            size = 1,
            chunks = mutableListOf("b".encodeToByteArray()),
            closeFailure = IllegalStateException("close failed"),
        )
        val result = DefaultProfileRepository(FakeProfileRemoteDataSource(), FakeProfileSessionStore()).updateProfile(
            deployment,
            "bad/target",
            ProfileUpdate(
                avatar = ProfileImageEdit.Upload(avatar),
                background = ProfileImageEdit.Upload(background),
            ),
        )

        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(result).error.code)
        assertEquals(1, avatar.closeCount)
        assertEquals(1, background.closeCount)
    }

    @Test
    fun cancellationIsNeverConvertedAndSourceIsClosed() = runTest {
        val image = FakeProfileImageSource(
            size = 1,
            chunks = mutableListOf(),
            readFailure = CancellationException("cancelled"),
        )
        val repository = DefaultProfileRepository(FakeProfileRemoteDataSource(), FakeProfileSessionStore())
        assertFailsWith<CancellationException> {
            repository.updateProfile(
                deployment,
                "@me",
                ProfileUpdate(avatar = ProfileImageEdit.Upload(image)),
            )
        }
        assertEquals(1, image.closeCount)
    }

    @Test
    fun unchangedUpdateRefreshesWithoutPatchOrUpload() = runTest {
        val remote = FakeProfileRemoteDataSource()
        val result = DefaultProfileRepository(remote, FakeProfileSessionStore()).updateProfile(
            deployment,
            "@me",
            ProfileUpdate(),
        )
        assertIs<OperationResult.Success<*>>(result)
        assertEquals(listOf("fetch-user:@me:token", "fetch-profile:@me:token"), remote.events)
    }
}

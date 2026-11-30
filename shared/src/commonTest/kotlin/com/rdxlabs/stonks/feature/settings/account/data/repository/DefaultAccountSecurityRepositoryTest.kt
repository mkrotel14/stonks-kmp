package com.rdxlabs.stonks.feature.settings.account.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRejection
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRemoteException
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class DefaultAccountSecurityRepositoryTest {
    private val deployment = AccountSecurityFixtures.deployment()
    private val credential = SessionCredential("session-secret", "session1")
    private val ticket = MfaTicket("mfa-ticket")

    @Test
    fun everyOperationUsesTheDeploymentKeyedCredentialAndMapsTransientResults() = runTest {
        val remote = FakeAccountSecurityRemoteDataSource()
        val store = authenticatedStore()
        val repository = DefaultAccountSecurityRepository(remote, store)

        assertEquals("account1", repository.getAccountInfo(deployment).success().id)
        assertEquals(true, repository.getMfaStatus(deployment).success().totpMfa)
        assertEquals(1, repository.getMfaMethods(deployment).success().size)
        assertEquals(
            "mfa-ticket",
            repository.acquireMfaTicket(deployment, MfaVerification.Password("password1")).success().token
        )
        assertEquals("abcde-fghjk", repository.viewRecoveryCodes(deployment, ticket).success().values.single())
        assertEquals("12345-67890", repository.regenerateRecoveryCodes(deployment, ticket).success().values.single())
        assertEquals("JBSWY3DPEHPK3PXP", repository.generateTotpSecret(deployment, ticket).success().value)
        repository.enableTotp(deployment, "123456").success()
        repository.disableTotp(deployment, ticket).success()
        repository.changeUsername(deployment, ChangeUsernameRequest("Trader", "password1")).success()
        repository.changeEmail(deployment, ChangeEmailRequest("new@example.com", "password1"), ticket).success()
        repository.changePassword(deployment, ChangePasswordRequest("password2", "password1"), ticket).success()
        repository.requestAccountDeletion(deployment, ticket).success()

        assertEquals(deployment.endpoints.api, remote.lastApi)
        assertEquals(credential.token, remote.lastSessionToken)
        assertEquals(0, store.writeCount, "tickets, codes, and secrets must never be persisted")
        assertEquals(credential, store.credentials[deployment.endpoints.api])
        assertEquals(
            listOf(
                "account", "status", "methods", "ticket", "viewRecovery", "regenerateRecovery", "generateTotp",
                "enableTotp", "disableTotp", "username", "email", "password", "deleteAccount",
            ),
            remote.calls,
        )
    }

    @Test
    fun removesCredentialOnlyForExplicitSessionRejection() = runTest {
        val cases = listOf(
            AccountSecurityRejection.MFA_TICKET,
            AccountSecurityRejection.MFA_VERIFICATION,
            AccountSecurityRejection.OTHER,
        )
        cases.forEach { rejection ->
            val store = authenticatedStore()
            val remote = FakeAccountSecurityRemoteDataSource().apply {
                failure = AccountSecurityRemoteException(unauthorized(), rejection)
            }
            val result = DefaultAccountSecurityRepository(remote, store).disableTotp(deployment, ticket)
            assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(result).error.code)
            assertEquals(
                credential,
                store.credentials[deployment.endpoints.api],
                "$rejection must preserve the session"
            )
            assertEquals(0, store.removeCount)
        }

        val store = authenticatedStore()
        val remote = FakeAccountSecurityRemoteDataSource().apply {
            failure = AccountSecurityRemoteException(unauthorized(), AccountSecurityRejection.SESSION)
        }
        DefaultAccountSecurityRepository(remote, store).disableTotp(deployment, ticket)
        assertNull(store.credentials[deployment.endpoints.api])
        assertEquals(1, store.removeCount)
    }

    @Test
    fun missingOrIsolatedDeploymentCredentialsNeverReachTheNetwork() = runTest {
        val remote = FakeAccountSecurityRemoteDataSource()
        val store = authenticatedStore()
        val other = AccountSecurityFixtures.deployment("https://other.example/api")

        val result = DefaultAccountSecurityRepository(remote, store).getAccountInfo(other)

        assertEquals(AppErrorCode.UNAUTHORIZED, assertIs<OperationResult.Failure>(result).error.code)
        assertEquals(emptyList(), remote.calls)
        assertEquals(credential, store.credentials[deployment.endpoints.api])
    }

    @Test
    fun deletionConfirmationDoesNotReadOrRemoveLocalCredentials() = runTest {
        val store = authenticatedStore().apply {
            readFailure = IllegalStateException("must not read")
            removeFailure = IllegalStateException("must not remove")
        }
        val remote = FakeAccountSecurityRemoteDataSource()
        val repository = DefaultAccountSecurityRepository(remote, store)

        repository.confirmAccountDeletion(
            deployment,
            ConfirmAccountDeletionRequest("0123456789abcdefghijklmnopqrstuv"),
        ).success()

        assertEquals(listOf("confirmDeletion"), remote.calls)
        assertEquals(deployment.endpoints.api, remote.lastApi)
        assertNull(remote.lastSessionToken)
        assertEquals(0, store.removeCount)
        assertEquals(credential, store.credentials[deployment.endpoints.api])
    }

    @Test
    fun successfulDisableRemovesTheSessionButDeletionRequestDoesNot() = runTest {
        val deletionStore = authenticatedStore()
        val deletionRepository = DefaultAccountSecurityRepository(FakeAccountSecurityRemoteDataSource(), deletionStore)
        deletionRepository.requestAccountDeletion(deployment, ticket).success()
        assertEquals(credential, deletionStore.credentials[deployment.endpoints.api])

        val disableStore = authenticatedStore()
        val disableRepository = DefaultAccountSecurityRepository(FakeAccountSecurityRemoteDataSource(), disableStore)
        disableRepository.disableAccount(deployment, ticket).success()
        assertNull(disableStore.credentials[deployment.endpoints.api])
        assertEquals(1, disableStore.removeCount)
    }

    @Test
    fun reportsStorageFailuresAndNeverSwallowsCancellation() = runTest {
        val failingStore = authenticatedStore().apply { readFailure = IllegalStateException("keystore detail") }
        val storageResult = DefaultAccountSecurityRepository(FakeAccountSecurityRemoteDataSource(), failingStore)
            .getMfaStatus(deployment)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(storageResult).error.code)

        val cancellingStore = authenticatedStore().apply { readFailure = CancellationException("cancelled") }
        assertFailsWith<CancellationException> {
            DefaultAccountSecurityRepository(FakeAccountSecurityRemoteDataSource(), cancellingStore)
                .getMfaStatus(deployment)
        }

        val cancellingRemote = FakeAccountSecurityRemoteDataSource().apply {
            failure = CancellationException("cancelled")
        }
        assertFailsWith<CancellationException> {
            DefaultAccountSecurityRepository(cancellingRemote, authenticatedStore()).getMfaStatus(deployment)
        }
    }

    private fun authenticatedStore(): FakeAccountSecuritySessionStore = FakeAccountSecuritySessionStore().apply {
        credentials[deployment.endpoints.api] = credential
    }

    private fun unauthorized(): AppError = AppError(
        AppErrorCode.UNAUTHORIZED,
        "Rejected",
        retryable = false,
    )

    private fun <T> OperationResult<T>.success(): T = assertIs<OperationResult.Success<T>>(this).value
}

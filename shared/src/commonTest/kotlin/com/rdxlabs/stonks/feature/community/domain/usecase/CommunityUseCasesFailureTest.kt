package com.rdxlabs.stonks.feature.community.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class CommunityUseCasesFailureTest {
    private val f = CommunityUseCaseFixtures

    @Test
    fun allUseCasesPreserveRepositoryFailures() = runTest {
        val expected = OperationResult.Failure(AppError(AppErrorCode.NETWORK_UNAVAILABLE, "offline", true))
        operations { FakeCommunityRepository().apply { failure = expected } }.forEach { (repository, invoke) ->
            assertSame(expected, invoke())
            assertEquals(1, repository.calls.size)
        }
    }

    @Test
    fun allUseCasesPreserveRepositoryCancellation() = runTest {
        operations { FakeCommunityRepository().apply { throwable = CancellationException("cancelled") } }
            .forEach { (repository, invoke) ->
                assertFailsWith<CancellationException> { invoke() }
                assertEquals(1, repository.calls.size)
            }
    }

    private fun operations(factory: () -> FakeCommunityRepository): List<Pair<FakeCommunityRepository, suspend () -> OperationResult<*>>> {
        val snapshot = f.snapshot(ownerId = f.ACTOR_ID)
        fun operation(block: suspend (FakeCommunityRepository) -> OperationResult<*>): Pair<FakeCommunityRepository, suspend () -> OperationResult<*>> {
            val repository = factory()
            return repository to { block(repository) }
        }
        return listOf(
            operation { UpdateServerUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.serverUpdate) },
            operation { CreateChannelUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.channelCreate) },
            operation { UpdateChannelUseCase(it)(f.deployment, snapshot, f.CHANNEL_ID, f.channelUpdate) },
            operation { DeleteChannelUseCase(it)(f.deployment, snapshot, f.CHANNEL_ID) },
            operation { ReplaceCategoriesUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.categories) },
            operation { CreateRoleUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.roleCreate) },
            operation { UpdateRoleUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.TARGET_ROLE, f.roleUpdate) },
            operation { DeleteRoleUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.TARGET_ROLE) },
            operation { SetRolePermissionsUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.rolePermissions) },
            operation { SetDefaultPermissionsUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.defaultPermissions) },
            operation { ListMembersUseCase(it)(f.deployment, snapshot, f.SERVER_ID, true) },
            operation { EditMemberUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.TARGET_ID, f.memberEdit) },
            operation { KickMemberUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.TARGET_ID) },
            operation { BanMemberUseCase(it)(f.deployment, snapshot, f.SERVER_ID, f.TARGET_ID, f.ban) },
            operation { ResolveInviteUseCase(it)(f.deployment, f.CODE) },
            operation { JoinInviteUseCase(it)(f.deployment, f.CODE) },
            operation { CreateInviteUseCase(it)(f.deployment, snapshot, f.CHANNEL_ID, f.inviteRequest) },
            operation { ListInvitesUseCase(it)(f.deployment, snapshot, f.SERVER_ID) },
            operation { RevokeInviteUseCase(it)(f.deployment, f.CODE) },
        )
    }
}

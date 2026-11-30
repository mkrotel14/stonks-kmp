package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.community.data.dto.CategoryDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionValueDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateServerRequestDto
import com.rdxlabs.stonks.feature.community.data.mapper.CommunityModelMapper
import com.rdxlabs.stonks.feature.community.data.mapper.CommunityRequestMapper
import com.rdxlabs.stonks.feature.community.data.source.CommunityRemoteDataSource
import com.rdxlabs.stonks.feature.community.data.source.RemoteJoinedInvite
import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.CategoryReplacementRequest

import com.rdxlabs.stonks.feature.community.domain.model.CommunityInvite
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.model.InviteJoinResult
import com.rdxlabs.stonks.feature.community.domain.model.MemberDirectory
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.model.ResolvedInvite
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreationResult
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetDefaultPermissionsRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.community.domain.validation.CommunityValidationIssue
import com.rdxlabs.stonks.feature.community.domain.validation.CommunityValidator
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride

import com.rdxlabs.stonks.feature.gateway.domain.model.Role
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import kotlinx.coroutines.CancellationException

internal class DefaultCommunityRepository(
    private val remoteDataSource: CommunityRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : CommunityRepository {
    override suspend fun updateServer(
        deployment: Deployment,
        serverId: String,
        request: ServerUpdateRequest,
    ): OperationResult<Server> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"), CommunityValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.server(
                remoteDataSource.updateServer(apiUrl, token, serverId, CommunityRequestMapper.updateServer(request)),
            )
        }
    }

    override suspend fun createChannel(
        deployment: Deployment,
        serverId: String,
        request: ChannelCreateRequest,
    ): OperationResult<Channel> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"), CommunityValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.channel(
                remoteDataSource.createChannel(apiUrl, token, serverId, CommunityRequestMapper.createChannel(request)),
            )
        }
    }

    override suspend fun updateChannel(
        deployment: Deployment,
        channelId: String,
        request: ChannelUpdateRequest,
    ): OperationResult<Channel> = operation {
        validate(CommunityValidator.validateId(channelId, "channelId"), CommunityValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.channel(
                remoteDataSource.updateChannel(apiUrl, token, channelId, CommunityRequestMapper.updateChannel(request)),
            )
        }
    }

    override suspend fun deleteChannel(deployment: Deployment, channelId: String): OperationResult<Unit> = operation {
        validate(CommunityValidator.validateId(channelId, "channelId"))
        authenticated(deployment) { apiUrl, token -> remoteDataSource.deleteChannel(apiUrl, token, channelId) }
    }

    override suspend fun replaceCategories(
        deployment: Deployment,
        serverId: String,
        request: CategoryReplacementRequest,
    ): OperationResult<Server> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"), CommunityValidator.validate(request))
        val update = UpdateServerRequestDto(
            categories = request.categories.map { CategoryDto(it.id, it.title, it.channelIds) },
        )
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.server(remoteDataSource.updateServer(apiUrl, token, serverId, update))
        }
    }

    override suspend fun createRole(
        deployment: Deployment,
        serverId: String,
        request: RoleCreateRequest,
    ): OperationResult<RoleCreationResult> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"), CommunityValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.createdRole(
                remoteDataSource.createRole(apiUrl, token, serverId, CommunityRequestMapper.createRole(request)),
            )
        }
    }

    override suspend fun updateRole(
        deployment: Deployment,
        serverId: String,
        roleId: String,
        request: RoleUpdateRequest,
    ): OperationResult<Role> = operation {
        validate(
            CommunityValidator.validateId(serverId, "serverId"),
            CommunityValidator.validateId(roleId, "roleId"),
            CommunityValidator.validate(request),
        )
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.role(
                roleId,
                remoteDataSource.updateRole(
                    apiUrl,
                    token,
                    serverId,
                    roleId,
                    CommunityRequestMapper.updateRole(request),
                ),
            )
        }
    }

    override suspend fun deleteRole(
        deployment: Deployment,
        serverId: String,
        roleId: String,
    ): OperationResult<Unit> = operation {
        validate(
            CommunityValidator.validateId(serverId, "serverId"),
            CommunityValidator.validateId(roleId, "roleId"),
        )
        authenticated(deployment) { apiUrl, token -> remoteDataSource.deleteRole(apiUrl, token, serverId, roleId) }
    }

    override suspend fun setRolePermissions(
        deployment: Deployment,
        serverId: String,
        request: SetRolePermissionsRequest,
    ): OperationResult<Server> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"), CommunityValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.server(
                remoteDataSource.setRolePermissions(
                    apiUrl,
                    token,
                    serverId,
                    request.roleId,
                    CommunityRequestMapper.rolePermissions(request),
                ),
            )
        }
    }

    override suspend fun setDefaultPermissions(
        deployment: Deployment,
        serverId: String,
        request: SetDefaultPermissionsRequest,
    ): OperationResult<Server> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.server(
                remoteDataSource.setDefaultPermissions(
                    apiUrl,
                    token,
                    serverId,
                    CommunityRequestMapper.defaultServerPermissions(request.permissions),
                ),
            )
        }
    }

    override suspend fun setChannelRolePermissions(
        deployment: Deployment,
        channelId: String,
        request: SetRolePermissionsRequest,
    ): OperationResult<Channel> = operation {
        validate(
            CommunityValidator.validateId(channelId, "channelId"),
            CommunityValidator.validateId(request.roleId, "roleId"),
            CommunityValidator.validate(request),
        )
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.channel(
                remoteDataSource.setChannelRolePermissions(
                    apiUrl,
                    token,
                    channelId,
                    request.roleId,
                    CommunityRequestMapper.rolePermissions(request),
                ),
            )
        }
    }

    override suspend fun setChannelDefaultPermissions(
        deployment: Deployment,
        channelId: String,
        permissions: PermissionOverride,
    ): OperationResult<Channel> = operation {
        validate(CommunityValidator.validateId(channelId, "channelId"))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.channel(
                remoteDataSource.setChannelDefaultPermissions(
                    apiUrl,
                    token,
                    channelId,
                    PermissionRequestDto(PermissionValueDto(allow = permissions.allow, deny = permissions.deny)),
                ),
            )
        }
    }

    override suspend fun listMembers(
        deployment: Deployment,
        serverId: String,
        excludeOffline: Boolean,
    ): OperationResult<MemberDirectory> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.memberDirectory(
                remoteDataSource.listMembers(apiUrl, token, serverId, excludeOffline),
            )
        }
    }

    override suspend fun editMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
        request: MemberEditRequest,
    ): OperationResult<Unit> = operation {
        validate(
            CommunityValidator.validateId(serverId, "serverId"),
            CommunityValidator.validateId(userId, "userId"),
            CommunityValidator.validate(request),
        )
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.editMember(
                apiUrl,
                token,
                serverId,
                userId,
                CommunityRequestMapper.editMember(request),
            )
        }
    }

    override suspend fun kickMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
    ): OperationResult<Unit> = operation {
        validate(
            CommunityValidator.validateId(serverId, "serverId"),
            CommunityValidator.validateId(userId, "userId"),
        )
        authenticated(deployment) { apiUrl, token -> remoteDataSource.kickMember(apiUrl, token, serverId, userId) }
    }

    override suspend fun banMember(
        deployment: Deployment,
        serverId: String,
        userId: String,
        request: BanMemberRequest,
    ): OperationResult<Unit> = operation {
        validate(
            CommunityValidator.validateId(serverId, "serverId"),
            CommunityValidator.validateId(userId, "userId"),
            CommunityValidator.validate(request),
        )
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.banMember(
                apiUrl,
                token,
                serverId,
                userId,
                CommunityRequestMapper.banMember(request),
            )
        }
    }

    override suspend fun resolveInvite(deployment: Deployment, code: String): OperationResult<ResolvedInvite> =
        operation {
            validate(CommunityValidator.validateInviteCode(code))
            authenticated(deployment) { apiUrl, token ->
                CommunityModelMapper.resolvedInvite(remoteDataSource.resolveInvite(apiUrl, token, code), code)
            }
        }

    override suspend fun joinInvite(deployment: Deployment, code: String): OperationResult<InviteJoinResult> =
        operation {
            validate(CommunityValidator.validateInviteCode(code))
            authenticated(deployment) { apiUrl, token ->
                when (val joined = remoteDataSource.joinInvite(apiUrl, token, code)) {
                    is RemoteJoinedInvite.Server -> CommunityModelMapper.joinedInvite(joined.value)
                    is RemoteJoinedInvite.Group -> InviteJoinResult.GroupCommunity(
                        channel = CommunityModelMapper.channel(joined.channel),
                        users = joined.users.map(CommunityModelMapper::user),
                    )
                }
            }
        }

    override suspend fun createInvite(
        deployment: Deployment,
        channelId: String,
        request: CreateInviteRequest,
    ): OperationResult<CommunityInvite> = operation {
        validate(CommunityValidator.validateId(channelId, "channelId"), CommunityValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.invite(
                remoteDataSource.createInvite(apiUrl, token, channelId, CommunityRequestMapper.createInvite(request)),
            )
        }
    }

    override suspend fun listInvites(
        deployment: Deployment,
        serverId: String,
    ): OperationResult<List<CommunityInvite>> = operation {
        validate(CommunityValidator.validateId(serverId, "serverId"))
        authenticated(deployment) { apiUrl, token ->
            CommunityModelMapper.invites(remoteDataSource.listInvites(apiUrl, token, serverId))
        }
    }

    override suspend fun revokeInvite(deployment: Deployment, code: String): OperationResult<Unit> = operation {
        validate(CommunityValidator.validateInviteCode(code))
        authenticated(deployment) { apiUrl, token -> remoteDataSource.revokeInvite(apiUrl, token, code) }
    }

    private suspend fun <T> authenticated(
        deployment: Deployment,
        block: suspend (apiUrl: String, token: String) -> T,
    ): T {
        val credential = try {
            sessionStore.read(deployment.key)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        } ?: throw DataException(expiredSession())

        return try {
            block(deployment.endpoints.api, credential.token)
        } catch (error: DataException) {
            if (error.error.code == AppErrorCode.UNAUTHORIZED) {
                try {
                    sessionStore.remove(deployment.key)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                    throw DataException(storageFailure())
                }
            }
            throw error
        }
    }

    private fun validate(vararg issueGroups: List<CommunityValidationIssue>) {
        val issues = issueGroups.flatMap { it }
        if (issues.isNotEmpty()) {
            throw DataException(
                AppError(
                    AppErrorCode.INVALID_INPUT,
                    issues.joinToString(separator = "; ") { "${it.field} ${it.message}" },
                    retryable = false,
                ),
            )
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (_: IllegalArgumentException) {
        OperationResult.Failure(invalidResponse())
    } catch (_: IllegalStateException) {
        OperationResult.Failure(invalidResponse())
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(AppErrorCode.UNKNOWN, "The community operation could not be completed.", retryable = false),
        )
    }

    private fun expiredSession(): AppError = AppError(
        AppErrorCode.UNAUTHORIZED,
        "Your session expired. Log in again.",
        retryable = false,
    )

    private fun storageFailure(): AppError = AppError(
        AppErrorCode.STORAGE_FAILURE,
        "Could not access secure session storage.",
        retryable = true,
    )

    private fun invalidResponse(): AppError = AppError(
        AppErrorCode.SERVER_FAILURE,
        "The server returned an invalid community response.",
        retryable = false,
    )
}

private val Deployment.key: String
    get() = endpoints.api

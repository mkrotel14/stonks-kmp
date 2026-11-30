package com.rdxlabs.stonks.feature.community.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.community.data.dto.BanMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.ChannelDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateInviteRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreatedRoleDto
import com.rdxlabs.stonks.feature.community.data.dto.DefaultServerPermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.InviteDto
import com.rdxlabs.stonks.feature.community.data.dto.InviteListDto
import com.rdxlabs.stonks.feature.community.data.dto.InvitePreviewDto
import com.rdxlabs.stonks.feature.community.data.dto.JoinedInviteDto
import com.rdxlabs.stonks.feature.community.data.dto.MemberDirectoryDto

import com.rdxlabs.stonks.feature.community.data.dto.PermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.RoleDto
import com.rdxlabs.stonks.feature.community.data.dto.ServerDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateServerRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UserDto
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject

internal class KtorCommunityRemoteDataSource(
    private val client: HttpClient,
) : CommunityRemoteDataSource {
    override suspend fun updateServer(
        apiUrl: String,
        token: String,
        serverId: String,
        request: UpdateServerRequestDto,
    ): ServerDto = execute {
        val response = client.patch(endpoint(apiUrl, "servers", serverId)) {
            authenticatedJson(token, request)
        }
        requireSuccess(response)
        val body = response.bodyAsText()
        if (body.isBlank()) {
            fetchServer(apiUrl, token, serverId)
        } else {
            requireValidJson(body)
            decodeOrNull(body, ServerDto.serializer()) ?: fetchServer(apiUrl, token, serverId)
        }
    }

    override suspend fun createChannel(
        apiUrl: String,
        token: String,
        serverId: String,
        request: CreateChannelRequestDto,
    ): ChannelDto = responseOperation(ChannelDto.serializer()) {
        client.post(endpoint(apiUrl, "servers", serverId, "channels")) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun updateChannel(
        apiUrl: String,
        token: String,
        channelId: String,
        request: UpdateChannelRequestDto,
    ): ChannelDto = responseOperation(ChannelDto.serializer()) {
        client.patch(endpoint(apiUrl, "channels", channelId)) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun deleteChannel(apiUrl: String, token: String, channelId: String) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "channels", channelId)) { sessionToken(token) }
        }
    }

    override suspend fun createRole(
        apiUrl: String,
        token: String,
        serverId: String,
        request: CreateRoleRequestDto,
    ): CreatedRoleDto = responseOperation(CreatedRoleDto.serializer()) {
        client.post(endpoint(apiUrl, "servers", serverId, "roles")) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun updateRole(
        apiUrl: String,
        token: String,
        serverId: String,
        roleId: String,
        request: UpdateRoleRequestDto,
    ): RoleDto = execute {
        val response = client.patch(endpoint(apiUrl, "servers", serverId, "roles", roleId)) {
            authenticatedJson(token, request)
        }
        requireSuccess(response)
        val body = response.bodyAsText()
        decodeOrNull(body, RoleDto.serializer()) ?: run {
            val roleElement = runCatching { json.parseToJsonElement(body).jsonObject["role"] }.getOrNull()
                ?: invalidResponse()
            runCatching { json.decodeFromJsonElement(RoleDto.serializer(), roleElement) }.getOrElse {
                invalidResponse()
            }
        }
    }

    override suspend fun deleteRole(apiUrl: String, token: String, serverId: String, roleId: String) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "servers", serverId, "roles", roleId)) { sessionToken(token) }
        }
    }

    override suspend fun setRolePermissions(
        apiUrl: String,
        token: String,
        serverId: String,
        roleId: String,
        request: PermissionRequestDto,
    ): ServerDto = responseOperation(ServerDto.serializer()) {
        client.put(endpoint(apiUrl, "servers", serverId, "permissions", roleId)) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun setDefaultPermissions(
        apiUrl: String,
        token: String,
        serverId: String,
        request: DefaultServerPermissionRequestDto,
    ): ServerDto = responseOperation(ServerDto.serializer()) {
        client.put(endpoint(apiUrl, "servers", serverId, "permissions", "default")) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun setChannelRolePermissions(
        apiUrl: String,
        token: String,
        channelId: String,
        roleId: String,
        request: PermissionRequestDto,
    ): ChannelDto = responseOperation(ChannelDto.serializer()) {
        client.put(endpoint(apiUrl, "channels", channelId, "permissions", roleId)) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun setChannelDefaultPermissions(
        apiUrl: String,
        token: String,
        channelId: String,
        request: PermissionRequestDto,
    ): ChannelDto = responseOperation(ChannelDto.serializer()) {
        client.put(endpoint(apiUrl, "channels", channelId, "permissions", "default")) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun listMembers(
        apiUrl: String,
        token: String,
        serverId: String,
        excludeOffline: Boolean,
    ): MemberDirectoryDto = responseOperation(MemberDirectoryDto.serializer()) {
        client.get(endpoint(apiUrl, "servers", serverId, "members")) {
            sessionToken(token)
            url.parameters.append("exclude_offline", excludeOffline.toString())
        }
    }

    override suspend fun editMember(
        apiUrl: String,
        token: String,
        serverId: String,
        userId: String,
        request: UpdateMemberRequestDto,
    ) {
        emptyOperation {
            client.patch(endpoint(apiUrl, "servers", serverId, "members", userId)) {
                authenticatedJson(token, request)
            }
        }
    }

    override suspend fun kickMember(apiUrl: String, token: String, serverId: String, userId: String) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "servers", serverId, "members", userId)) {
                authenticatedJson(token, buildJsonObject {})
            }
        }
    }

    override suspend fun banMember(
        apiUrl: String,
        token: String,
        serverId: String,
        userId: String,
        request: BanMemberRequestDto,
    ) {
        emptyOperation {
            client.put(endpoint(apiUrl, "servers", serverId, "bans", userId)) {
                authenticatedJson(token, request)
            }
        }
    }

    override suspend fun resolveInvite(apiUrl: String, token: String, code: String): InvitePreviewDto =
        responseOperation(InvitePreviewDto.serializer()) {
            client.get(endpoint(apiUrl, "invites", code)) { sessionToken(token) }
        }

    override suspend fun joinInvite(apiUrl: String, token: String, code: String): RemoteJoinedInvite = execute {
        val response = client.post(endpoint(apiUrl, "invites", code)) { sessionToken(token) }
        requireSuccess(response)
        val body = response.bodyAsText()
        val element = try {
            json.parseToJsonElement(body).jsonObject
        } catch (_: SerializationException) {
            invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
        if ("server" in element) {
            RemoteJoinedInvite.Server(decode(body, JoinedInviteDto.serializer()))
        } else {
            val group = decode(body, JoinedGroupInviteDto.serializer())
            RemoteJoinedInvite.Group(group.channel, group.users)
        }
    }

    override suspend fun createInvite(
        apiUrl: String,
        token: String,
        channelId: String,
        request: CreateInviteRequestDto,
    ): InviteDto = responseOperation(InviteDto.serializer()) {
        client.post(endpoint(apiUrl, "channels", channelId, "invites")) {
            authenticatedJson(token, request)
        }
    }

    override suspend fun listInvites(apiUrl: String, token: String, serverId: String): List<InviteDto> = execute {
        val response = client.get(endpoint(apiUrl, "servers", serverId, "invites")) { sessionToken(token) }
        requireSuccess(response)
        val body = response.bodyAsText()
        decodeOrNull(body, ListSerializer(InviteDto.serializer()))
            ?: decodeOrNull(body, InviteListDto.serializer())?.invites
            ?: invalidResponse()
    }

    override suspend fun revokeInvite(apiUrl: String, token: String, code: String) {
        emptyOperation {
            client.delete(endpoint(apiUrl, "invites", code)) { sessionToken(token) }
        }
    }

    private suspend fun fetchServer(apiUrl: String, token: String, serverId: String): ServerDto =
        responseOperation(ServerDto.serializer()) {
            client.get(endpoint(apiUrl, "servers", serverId)) { sessionToken(token) }
        }


    private suspend fun emptyOperation(request: suspend () -> HttpResponse) {
        execute {
            val response = request()
            requireSuccess(response)
            val body = response.bodyAsText()
            if (body.isNotBlank()) requireValidJson(body)
        }
    }

    private suspend fun <T> responseOperation(
        serializer: KSerializer<T>,
        request: suspend () -> HttpResponse,
    ): T = execute {
        val response = request()
        requireSuccess(response)
        decode(response.bodyAsText(), serializer)
    }

    private fun requireSuccess(response: HttpResponse) {
        val status = response.status.value
        if (status in 200..299) return
        throw DataException(
            when (status) {
                401, 403 -> AppError(
                    AppErrorCode.UNAUTHORIZED,
                    "Your session is not authorized for this request.",
                    false
                )

                404 -> AppError(AppErrorCode.NOT_FOUND, "The requested community resource was not found.", false)
                429 -> AppError(AppErrorCode.RATE_LIMITED, "Too many requests. Try again shortly.", true)
                in 400..499 -> AppError(AppErrorCode.INVALID_INPUT, "The server rejected the community request.", false)
                else -> AppError(
                    AppErrorCode.SERVER_FAILURE,
                    "The server could not complete the community request.",
                    true
                )
            },
        )
    }

    private fun <T> decode(body: String, serializer: KSerializer<T>): T =
        decodeOrNull(body, serializer) ?: invalidResponse()

    private fun requireValidJson(body: String) {
        try {
            json.parseToJsonElement(body)
        } catch (_: SerializationException) {
            invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
    }

    private fun <T> decodeOrNull(body: String, serializer: KSerializer<T>): T? {
        if (body.isBlank()) return null
        return try {
            json.decodeFromString(serializer, body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (_: Throwable) {
        throw DataException(
            AppError(
                AppErrorCode.NETWORK_UNAVAILABLE,
                "The community service is unavailable. Try again.",
                retryable = true,
            ),
        )
    }

    private fun endpoint(apiUrl: String, vararg segments: String): String = URLBuilder(apiUrl).apply {
        appendPathSegments(segments.toList(), encodeSlash = true)
    }.buildString()

    private fun HttpRequestBuilder.sessionToken(token: String) {
        header("x-session-token", token)
    }

    private inline fun <reified T> HttpRequestBuilder.authenticatedJson(token: String, body: T) {
        sessionToken(token)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(
            AppErrorCode.SERVER_FAILURE,
            "The server returned an invalid community response.",
            retryable = false,
        ),
    )

    private companion object {
        val json: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
    }
}

@Serializable
private data class JoinedGroupInviteDto(
    val channel: ChannelDto,
    val users: List<UserDto> = emptyList(),
)

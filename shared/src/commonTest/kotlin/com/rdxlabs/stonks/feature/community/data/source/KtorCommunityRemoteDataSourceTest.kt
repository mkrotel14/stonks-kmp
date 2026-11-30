package com.rdxlabs.stonks.feature.community.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.community.data.dto.BanMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateInviteRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.CreateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.DefaultServerPermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.PermissionValueDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateChannelRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateMemberRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateRoleRequestDto
import com.rdxlabs.stonks.feature.community.data.dto.UpdateServerRequestDto
import com.rdxlabs.stonks.feature.community.data.mapper.CommunityTestFixtures
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KtorCommunityRemoteDataSourceTest {
    private val apiUrl = "https://chat.example.com/api"
    private val token = "session"
    private val fixture = CommunityTestFixtures

    @Test
    fun everyOperationUsesTheExpectedMethodPathHeadersBodyAndQuery() = runTest {
        data class Expected(
            val method: HttpMethod,
            val path: String,
            val body: String? = null,
            val query: String = "",
            val response: String = "",
        )

        val expected = listOf(
            Expected(HttpMethod.Patch, "/api/servers/server", """{"name":"Renamed"}""", response = fixture.serverJson),
            Expected(
                HttpMethod.Post,
                "/api/servers/server/channels",
                """{"type":"Text","name":"general"}""",
                response = fixture.channelJson
            ),
            Expected(
                HttpMethod.Patch,
                "/api/channels/channel",
                """{"name":"renamed"}""",
                response = fixture.channelJson
            ),
            Expected(HttpMethod.Delete, "/api/channels/channel"),
            Expected(
                HttpMethod.Post,
                "/api/servers/server/roles",
                """{"name":"Trader"}""",
                response = fixture.createdRoleJson
            ),
            Expected(
                HttpMethod.Patch,
                "/api/servers/server/roles/role",
                """{"name":"Renamed"}""",
                response = fixture.roleJson
            ),
            Expected(HttpMethod.Delete, "/api/servers/server/roles/role"),
            Expected(
                HttpMethod.Put,
                "/api/servers/server/permissions/role",
                """{"permissions":{"allow":7,"deny":2}}""",
                response = fixture.serverJson
            ),
            Expected(
                HttpMethod.Put,
                "/api/servers/server/permissions/default",
                """{"permissions":42}""",
                response = fixture.serverJson
            ),
            Expected(
                HttpMethod.Get,
                "/api/servers/server/members",
                query = "exclude_offline=true",
                response = fixture.directoryJson
            ),
            Expected(HttpMethod.Patch, "/api/servers/server/members/user", """{"nickname":"Ada"}"""),
            Expected(HttpMethod.Delete, "/api/servers/server/members/user", "{}"),
            Expected(
                HttpMethod.Put,
                "/api/servers/server/bans/user",
                """{"reason":"spam","delete_message_seconds":60}"""
            ),
            Expected(HttpMethod.Get, "/api/invites/invite", response = fixture.previewJson),
            Expected(HttpMethod.Post, "/api/invites/invite", response = fixture.joinedServerJson),
            Expected(
                HttpMethod.Post,
                "/api/channels/channel/invites",
                """{"max_uses":10,"expires":"later"}""",
                response = fixture.inviteJson
            ),
            Expected(HttpMethod.Get, "/api/servers/server/invites", response = "[${fixture.inviteJson}]"),
            Expected(HttpMethod.Delete, "/api/invites/invite"),
        )
        var index = 0
        val engine = MockEngine { request ->
            val item = expected[index++]
            assertEquals(item.method, request.method)
            assertEquals(item.path, request.url.encodedPath)
            assertEquals(item.query, request.url.encodedQuery)
            assertEquals(token, request.headers["x-session-token"])
            if (item.body == null) {
                assertEquals("", request.bodyText())
                assertNull(request.headers[HttpHeaders.ContentType])
            } else {
                assertEquals(ContentType.Application.Json, request.body.contentType)

                assertEquals(Json.parseToJsonElement(item.body), Json.parseToJsonElement(request.bodyText()))
            }
            respondJson(item.response)
        }
        val source = source(engine)

        source.updateServer(apiUrl, token, "server", UpdateServerRequestDto(name = "Renamed"))
        source.createChannel(apiUrl, token, "server", CreateChannelRequestDto("Text", "general"))
        source.updateChannel(apiUrl, token, "channel", UpdateChannelRequestDto(name = "renamed"))
        source.deleteChannel(apiUrl, token, "channel")
        source.createRole(apiUrl, token, "server", CreateRoleRequestDto("Trader"))
        source.updateRole(apiUrl, token, "server", "role", UpdateRoleRequestDto(name = "Renamed"))
        source.deleteRole(apiUrl, token, "server", "role")
        source.setRolePermissions(apiUrl, token, "server", "role", PermissionRequestDto(PermissionValueDto(7, 2)))
        source.setDefaultPermissions(apiUrl, token, "server", DefaultServerPermissionRequestDto(42))
        source.listMembers(apiUrl, token, "server", true)
        source.editMember(apiUrl, token, "server", "user", UpdateMemberRequestDto(nickname = "Ada"))
        source.kickMember(apiUrl, token, "server", "user")
        source.banMember(apiUrl, token, "server", "user", BanMemberRequestDto("spam", 60))
        source.resolveInvite(apiUrl, token, "invite")
        source.joinInvite(apiUrl, token, "invite")
        source.createInvite(apiUrl, token, "channel", CreateInviteRequestDto(10, "later"))
        source.listInvites(apiUrl, token, "server")
        source.revokeInvite(apiUrl, token, "invite")

        assertEquals(expected.size, index)
    }

    @Test
    fun serverPatchFallsBackToGetForBlankOrStructurallyDifferentJson() = runTest {
        listOf("", "{}").forEach { patchBody ->
            var calls = 0
            val engine = MockEngine { request ->
                when (calls++) {
                    0 -> {
                        assertEquals(HttpMethod.Patch, request.method)
                        respondJson(patchBody)
                    }

                    else -> {
                        assertEquals(HttpMethod.Get, request.method)
                        assertEquals("/api/servers/server", request.url.encodedPath)
                        respondJson(fixture.serverJson)
                    }
                }
            }

            val server = source(engine).updateServer(apiUrl, token, "server", UpdateServerRequestDto(name = "Renamed"))
            assertEquals("server", server.id)
            assertEquals(2, calls)
        }
    }

    @Test
    fun serverPatchRejectsNonJsonInsteadOfFallingBack() = runTest {
        val failure = assertFailsWith<DataException> {
            source(MockEngine { respond("accepted", HttpStatusCode.OK) })
                .updateServer(apiUrl, token, "server", UpdateServerRequestDto())
        }
        assertInvalidResponse(failure)
    }

    @Test
    fun updateRoleAcceptsRootAndNestedRepresentations() = runTest {
        listOf(
            fixture.roleJson to "Trader",
            """{"role":${fixture.roleJson}}""" to "Trader",
        ).forEach { (body, expectedName) ->
            val role = source(MockEngine { respondJson(body) })
                .updateRole(apiUrl, token, "server", "role", UpdateRoleRequestDto())
            assertEquals(expectedName, role.name)
        }
    }

    @Test
    fun listInvitesAcceptsArrayAndWrapperRepresentations() = runTest {
        listOf(
            "[${fixture.inviteJson}]",
            """{"invites":[${fixture.inviteJson}]}""",
        ).forEach { body ->
            val invites = source(MockEngine { respondJson(body) }).listInvites(apiUrl, token, "server")
            assertEquals("invite", invites.single().code)
        }
    }

    @Test
    fun joinInviteAcceptsServerAndGroupRepresentations() = runTest {
        val server = source(MockEngine { respondJson(fixture.joinedServerJson) }).joinInvite(apiUrl, token, "invite")
        assertEquals("server", assertIs<RemoteJoinedInvite.Server>(server).value.server.id)

        val group = source(MockEngine { respondJson(fixture.joinedGroupJson) }).joinInvite(apiUrl, token, "invite")
        val joinedGroup = assertIs<RemoteJoinedInvite.Group>(group)
        assertEquals("channel", joinedGroup.channel.id)
        assertEquals("user", joinedGroup.users.single().id)
    }

    @Test
    fun emptyMutationsAcceptBlankOrJsonResponses() = runTest {
        listOf("", "{}", "[]").forEach { body ->
            source(MockEngine { respondJson(body) }).deleteChannel(apiUrl, token, "channel")
        }
    }

    @Test
    fun emptyMutationsRejectNonJsonSuccess() = runTest {
        val thrown = runCatching {
            source(MockEngine { respond("{", HttpStatusCode.OK) }).deleteRole(apiUrl, token, "server", "role")
        }.exceptionOrNull()
        val failure = assertIs<DataException>(thrown, "A non-JSON HTTP 200 body must be rejected: $thrown")
        assertInvalidResponse(failure)
    }

    @Test
    fun malformedStructuredSuccessesAreRejected() = runTest {
        listOf("", "not-json", "{}").forEach { body ->
            val failure = assertFailsWith<DataException> {
                source(MockEngine { respondJson(body) }).createChannel(
                    apiUrl,
                    token,
                    "server",
                    CreateChannelRequestDto("Text", "general"),
                )
            }
            assertInvalidResponse(failure)
        }
        val malformedJoin = assertFailsWith<DataException> {
            source(MockEngine { respondJson("[]") }).joinInvite(apiUrl, token, "invite")
        }
        assertInvalidResponse(malformedJoin)
    }

    @Test
    fun mapsEveryHttpStatusFamilyToTheExpectedSafeError() = runTest {
        data class Case(val status: HttpStatusCode, val code: AppErrorCode, val retryable: Boolean)

        val cases = listOf(
            Case(HttpStatusCode.Unauthorized, AppErrorCode.UNAUTHORIZED, false),
            Case(HttpStatusCode.Forbidden, AppErrorCode.UNAUTHORIZED, false),
            Case(HttpStatusCode.NotFound, AppErrorCode.NOT_FOUND, false),
            Case(HttpStatusCode.TooManyRequests, AppErrorCode.RATE_LIMITED, true),
            Case(HttpStatusCode.BadRequest, AppErrorCode.INVALID_INPUT, false),
            Case(HttpStatusCode(418, "I'm a teapot"), AppErrorCode.INVALID_INPUT, false),
            Case(HttpStatusCode.InternalServerError, AppErrorCode.SERVER_FAILURE, true),
        )
        cases.forEach { case ->
            val failure = assertFailsWith<DataException> {
                source(MockEngine { respond("backend secret", case.status) }).resolveInvite(apiUrl, token, "invite")
            }
            assertEquals(case.code, failure.error.code)
            assertEquals(case.retryable, failure.error.retryable)
            assertTrue("backend secret" !in failure.error.message)
        }
    }

    @Test
    fun networkFailuresAreMappedButCancellationIsPreserved() = runTest {
        val network = assertFailsWith<DataException> {
            source(MockEngine { error("socket closed") }).resolveInvite(apiUrl, token, "invite")
        }
        assertEquals(AppErrorCode.NETWORK_UNAVAILABLE, network.error.code)
        assertTrue(network.error.retryable)

        assertFailsWith<CancellationException> {
            source(MockEngine { throw CancellationException("cancelled") }).resolveInvite(apiUrl, token, "invite")
        }
    }

    private fun source(engine: HttpClientEngine): KtorCommunityRemoteDataSource =
        KtorCommunityRemoteDataSource(
            HttpClient(engine) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true; explicitNulls = false })
                }
            },
        )

    private fun assertInvalidResponse(failure: DataException) {
        assertEquals(AppErrorCode.SERVER_FAILURE, failure.error.code)
        assertEquals(false, failure.error.retryable)
    }
}

private suspend fun HttpRequestData.bodyText(): String = when (val content = body) {
    is TextContent -> content.text
    is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
    is OutgoingContent.NoContent -> ""
    else -> error("Unexpected request body ${content::class}")
}

private fun MockRequestHandleScope.respondJson(
    content: String,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(
    content = content,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

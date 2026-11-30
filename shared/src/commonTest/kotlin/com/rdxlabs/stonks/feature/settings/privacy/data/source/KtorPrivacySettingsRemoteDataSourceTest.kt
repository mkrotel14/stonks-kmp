package com.rdxlabs.stonks.feature.settings.privacy.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejection
import com.rdxlabs.stonks.feature.settings.privacy.data.model.SessionRejectionException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KtorPrivacySettingsRemoteDataSourceTest {
    @Test
    fun operationsUseVerifiedRoutesAndSessionAuthentication() = runTest {
        var call = 0
        val engine = MockEngine { request ->
            assertEquals("token", request.headers["x-session-token"])
            when (call++) {
                0 -> {
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/api/users/@me", request.url.encodedPath)
                    respondJson("""{"_id":"self","username":"me","relations":[{"_id":"user","status":"Blocked"}]}""")
                }

                1 -> {
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/api/users/user", request.url.encodedPath)
                    respondJson(USER)
                }

                else -> {
                    assertEquals(HttpMethod.Delete, request.method)
                    assertEquals("/api/users/user/block", request.url.encodedPath)
                    respondJson(USER)
                }
            }
        }
        val source = KtorPrivacySettingsRemoteDataSource(HttpClient(engine))

        assertEquals("user", source.fetchCurrentUser(API, "token").relations.single().userId)
        assertEquals("Ada", source.fetchUser(API, "token", "user").displayName)
        assertEquals("user", source.unblockUser(API, "token", "user").id)
        assertEquals(3, call)
    }

    @Test
    fun malformedAndHttpFailuresAreTyped() = runTest {
        val malformed = assertFailsWith<DataException> {
            KtorPrivacySettingsRemoteDataSource(HttpClient(MockEngine { respondJson("{}") }))
                .fetchCurrentUser(API, "token")
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, malformed.error.code)

        val missing = assertFailsWith<DataException> {
            KtorPrivacySettingsRemoteDataSource(HttpClient(MockEngine { respondJson("{}", HttpStatusCode.NotFound) }))
                .fetchUser(API, "token", "missing")
        }
        assertEquals(AppErrorCode.NOT_FOUND, missing.error.code)
    }

    @Test
    fun unauthorizedIsInvalidSessionAndForbiddenIsPermissionDenied() = runTest {
        val invalid = assertFailsWith<SessionRejectionException> {
            KtorPrivacySettingsRemoteDataSource(HttpClient(MockEngine {
                respondJson("{}", HttpStatusCode.Unauthorized)
            })).fetchCurrentUser(API, "token")
        }
        assertEquals(SessionRejection.INVALID_SESSION, invalid.rejection)

        val denied = assertFailsWith<SessionRejectionException> {
            KtorPrivacySettingsRemoteDataSource(HttpClient(MockEngine {
                respondJson("{}", HttpStatusCode.Forbidden)
            })).unblockUser(API, "token", "user")
        }
        assertEquals(SessionRejection.PERMISSION_DENIED, denied.rejection)
    }

    private companion object {
        const val API: String = "https://chat.example/api"
        const val USER: String = "{\"_id\":\"user\",\"username\":\"ada\",\"display_name\":\"Ada\"}"
    }
}

private fun io.ktor.client.engine.mock.MockRequestHandleScope.respondJson(
    body: String,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(body, status, headersOf("Content-Type", ContentType.Application.Json.toString()))

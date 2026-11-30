package com.rdxlabs.stonks.feature.settings.profile.data.source

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDataPatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfilePatchDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileRemoveFieldDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileStatusPatchDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.MultiPartFormDataContent

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.toByteArray
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class KtorProfileRemoteDataSourceTest {
    @Test
    fun fetchesUserAndProfileFromExactAuthenticatedPaths() = runTest {
        var count = 0
        val engine = MockEngine { request ->
            assertEquals("token", request.headers["x-session-token"])
            when (count++) {
                0 -> {
                    assertEquals(HttpMethod.Get, request.method)
                    assertEquals("/api/users/user-id", request.url.encodedPath)
                    respondJson("""{"_id":"user-id","username":"User"}""")
                }

                else -> {
                    assertEquals("/api/users/user-id/profile", request.url.encodedPath)
                    respondJson("""{"content":"About"}""")
                }
            }
        }
        val source = source(engine)
        assertEquals("user-id", source.fetchUser(API, "token", "user-id").id)
        assertEquals("About", source.fetchProfile(API, "token", "user-id").content)
    }

    @Test
    fun patchUsesNestedPayloadAndRemoveArrayWithoutNullPlaceholders() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Patch, request.method)
            assertEquals("/api/users/@me", request.url.encodedPath)
            assertEquals("token", request.headers["x-session-token"])
            val body = Json.parseToJsonElement(request.bodyText()).jsonObject
            assertEquals("Busy", body.getValue("status").jsonObject.getValue("presence").jsonPrimitive.content)
            assertEquals(
                "background-id",
                body.getValue("profile").jsonObject.getValue("background").jsonPrimitive.content
            )
            assertEquals(listOf("Avatar"), body.getValue("remove").jsonArray.map { it.jsonPrimitive.content })
            assertTrue("display_name" !in body)
            respondJson("""{"_id":"user-id","username":"User","status":{"presence":"Busy"}}""")
        }
        source(engine).patchProfile(
            API,
            "token",
            "@me",
            ProfilePatchDto(
                status = ProfileStatusPatchDto(presence = "Busy"),
                profile = ProfileDataPatchDto(background = "background-id"),
                remove = listOf(ProfileRemoveFieldDto.AVATAR),
            ),
        )
    }

    @Test
    fun uploadsMultipartToExactAutumnTag() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/backgrounds", request.url.encodedPath)
            assertEquals("token", request.headers["x-session-token"])
            val multipart = assertIs<MultiPartFormDataContent>(request.body)
            val wire = multipart.bytes().decodeToString()
            assertTrue("name=file" in wire)
            assertTrue("filename=\"photo.png\"" in wire)
            assertTrue("Content-Type: image/png" in wire)
            assertTrue("pixels" in wire)
            respondJson("""{"id":"upload-id"}""")
        }
        assertEquals(
            "upload-id",
            source(engine).uploadImage(
                AUTUMN,
                "token",
                "backgrounds",
                "photo.png",
                "image/png",
                "pixels".encodeToByteArray()
            ),
        )
    }

    @Test
    fun mapsAllRelevantHttpFailureClassesAndRejectsMalformedSuccess() = runTest {
        val authorizationExpectations = listOf(
            HttpStatusCode.Unauthorized to ProfileAuthorizationFailure.INVALID_SESSION,
            HttpStatusCode.Forbidden to ProfileAuthorizationFailure.PERMISSION_DENIED,
        )
        authorizationExpectations.forEach { (status, classification) ->
            val failure = assertFailsWith<ProfileHttpException> {
                source(MockEngine { respond("failure", status) }).fetchUser(API, "token", "user")
            }
            assertEquals(AppErrorCode.UNAUTHORIZED, failure.error.code)
            assertEquals(classification, failure.authorizationFailure)
        }
        val expectations = listOf(
            HttpStatusCode.NotFound to AppErrorCode.NOT_FOUND,
            HttpStatusCode.TooManyRequests to AppErrorCode.RATE_LIMITED,
            HttpStatusCode.BadRequest to AppErrorCode.INVALID_INPUT,
            HttpStatusCode.InternalServerError to AppErrorCode.SERVER_FAILURE,
        )
        expectations.forEach { (status, code) ->
            val failure = assertFailsWith<DataException> {
                source(MockEngine { respond("failure", status) }).fetchUser(API, "token", "user")
            }
            assertEquals(code, failure.error.code)
        }
        val malformed = assertFailsWith<DataException> {
            source(MockEngine { respondJson("not-json") }).fetchUser(API, "token", "user")
        }
        assertEquals(AppErrorCode.SERVER_FAILURE, malformed.error.code)
    }

    private fun source(engine: HttpClientEngine): KtorProfileRemoteDataSource = KtorProfileRemoteDataSource(
        HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        },
    )

    private companion object {
        const val API = "https://chat.example/api"
        const val AUTUMN = "https://autumn.example"
    }
}

private suspend fun io.ktor.client.request.HttpRequestData.bodyText(): String = when (val content = body) {
    is TextContent -> content.text
    is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
    else -> error("Unexpected request body ${content::class}")
}

private suspend fun MultiPartFormDataContent.bytes(): ByteArray = coroutineScope {
    val channel = ByteChannel()
    launch {
        writeTo(channel)
        channel.close()
    }
    channel.toByteArray()
}

private fun MockRequestHandleScope.respondJson(content: String) = respond(
    content,
    HttpStatusCode.OK,
    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)

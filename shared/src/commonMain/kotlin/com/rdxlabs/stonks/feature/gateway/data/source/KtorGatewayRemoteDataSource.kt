package com.rdxlabs.stonks.feature.gateway.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.data.dto.UserDto
import com.rdxlabs.stonks.feature.gateway.data.protocol.GatewayProtocolDecoder
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.websocket.Frame
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class KtorGatewayRemoteDataSource(
    private val client: HttpClient,
    private val json: Json,
    private val advertiseMobile: Boolean = false,
) : GatewayRemoteDataSource {
    override suspend fun connect(deployment: Deployment, token: String): GatewayConnection = try {
        val userResponse = client.get("${deployment.endpoints.api.trimEnd('/')}/users/@me") {
            header("x-session-token", token)
        }
        if (userResponse.status.value == 401 || userResponse.status.value == 403) throw unauthorized()
        if (userResponse.status.value !in 200..299) throw unavailable()
        val currentUser = userResponse.body<UserDto>()

        val session = client.webSocketSession(buildGatewayUrl(deployment.endpoints.websocket, advertiseMobile))
        session.send(
            Frame.Text(
                buildJsonObject {
                    put("type", "Authenticate")
                    put("token", token)
                }.toString(),
            ),
        )
        KtorGatewayConnection(session, currentUser, GatewayProtocolDecoder(json))
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        throw error
    } catch (_: Throwable) {
        throw unavailable()
    }

    private fun unauthorized(): DataException = DataException(
        AppError(AppErrorCode.UNAUTHORIZED, "The gateway session could not be authenticated.", retryable = false),
    )

    private fun unavailable(): DataException = DataException(
        AppError(AppErrorCode.NETWORK_UNAVAILABLE, "The gateway is unavailable.", retryable = true),
    )
}

internal fun buildGatewayUrl(value: String, advertiseMobile: Boolean = false): String {
    val builder = URLBuilder(Url(value))
    builder.parameters.append("version", "1")
    builder.parameters.append("format", "json")
    if (advertiseMobile) builder.parameters["client"] = "mobile"
    listOf("users", "servers", "channels", "members", "channel_unreads", "voice_states").forEach {
        builder.parameters.append("ready", it)
    }
    return builder.buildString()
}

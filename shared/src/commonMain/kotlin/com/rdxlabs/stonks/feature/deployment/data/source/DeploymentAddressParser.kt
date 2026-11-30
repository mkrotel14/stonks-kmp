package com.rdxlabs.stonks.feature.deployment.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import io.ktor.http.Url

internal object DeploymentAddressParser {
    const val OFFICIAL_DEPLOYMENT: String = "https://stoat.chat"
    const val OFFICIAL_API: String = "https://api.stoat.chat"

    fun parse(value: String): ParsedDeploymentAddress {
        val url = parseUrl(
            value = value.trim().substringBefore('#'),
            errorMessage = "Enter a complete HTTP or HTTPS deployment URL.",
        )
        if (url.user != null || url.password != null) {
            fail("Do not include credentials in the deployment address.")
        }

        val origin = origin(url)
        val candidates = if (url.host == "stoat.chat" || url.host == "api.stoat.chat") {
            listOf(OFFICIAL_API)
        } else {
            buildList {
                val path = url.encodedPath.trimEnd('/')
                if (path.endsWith("/api") || url.host.startsWith("api.")) {
                    add(url.toString().trimEnd('/'))
                }
                add("$origin/api")
                if (path.isNotEmpty() && path != "/" && !path.endsWith("/app")) {
                    add(url.toString().trimEnd('/'))
                }
            }.distinct()
        }

        return ParsedDeploymentAddress(origin, url.host, candidates)
    }

    fun isHttpEndpoint(value: String): Boolean = isEndpoint(value, setOf("http", "https"))

    fun isWebSocketEndpoint(value: String): Boolean = isEndpoint(value, setOf("ws", "wss"))

    fun host(value: String): String = Url(value).host

    private fun isEndpoint(value: String, schemes: Set<String>): Boolean = runCatching {
        val url = Url(value)
        value.contains("://") && url.protocol.name in schemes && url.host.isNotBlank() &&
            url.user == null && url.password == null
    }.getOrDefault(false)

    private fun parseUrl(value: String, errorMessage: String): Url {
        val url = runCatching {
            require(value.contains("://"))
            Url(value)
        }.getOrElse { fail(errorMessage) }
        if (url.protocol.name !in setOf("http", "https") || url.host.isBlank()) {
            fail(errorMessage)
        }
        return url
    }

    private fun origin(url: Url): String = buildString {
        append(url.protocol.name)
        append("://")
        if (':' in url.host && !url.host.startsWith('[')) {
            append('[')
            append(url.host)
            append(']')
        } else {
            append(url.host)
        }
        if (url.specifiedPort != 0 && url.specifiedPort != url.protocol.defaultPort) {
            append(':')
            append(url.specifiedPort)
        }
    }

    private fun fail(message: String): Nothing = throw DataException(
        AppError(AppErrorCode.INVALID_INPUT, message, retryable = false),
    )
}

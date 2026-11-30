package com.rdxlabs.stonks.feature.settings.privacy.data.mapper

internal object TrustedDomainMapper {
    fun normalize(host: String): String = host.trim().lowercase().trimEnd('.')

    fun normalizeAll(hosts: List<String>): List<String>? {
        val normalized = hosts.map(::normalize)
        if (normalized.any(String::isBlank)) return null
        return normalized.distinct().sorted()
    }
}

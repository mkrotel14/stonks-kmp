package com.rdxlabs.stonks.feature.authentication.domain.usecase

internal fun String?.normalizedOptional(preserveWhitespace: Boolean = false): String? {
    val value = this ?: return null
    if (value.trim().isEmpty()) return null
    return if (preserveWhitespace) value else value.trim()
}

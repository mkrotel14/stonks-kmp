package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public sealed interface PreferenceUpdate<out T> {
    public data object Keep : PreferenceUpdate<Nothing>

    public data class Set<T>(val value: T) : PreferenceUpdate<T>
}

internal fun <T> PreferenceUpdate<T>.resolve(current: T): T = when (this) {
    PreferenceUpdate.Keep -> current
    is PreferenceUpdate.Set -> value
}

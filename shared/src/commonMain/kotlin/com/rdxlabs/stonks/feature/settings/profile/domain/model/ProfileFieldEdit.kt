package com.rdxlabs.stonks.feature.settings.profile.domain.model

public sealed interface ProfileFieldEdit<out T> {
    public data object Unchanged : ProfileFieldEdit<Nothing>

    public data class Set<T>(val value: T) : ProfileFieldEdit<T>

    public data object Clear : ProfileFieldEdit<Nothing>
}

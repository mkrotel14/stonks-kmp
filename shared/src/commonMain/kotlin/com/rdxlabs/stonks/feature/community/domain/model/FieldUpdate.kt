package com.rdxlabs.stonks.feature.community.domain.model

public sealed interface FieldUpdate<out T> {
    public data object Unchanged : FieldUpdate<Nothing>

    public data class Set<T>(val value: T) : FieldUpdate<T>

    public data object Clear : FieldUpdate<Nothing>
}

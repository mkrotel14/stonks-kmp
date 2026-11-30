package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface MessageValueChange<out T> {
    public data object Unchanged : MessageValueChange<Nothing>
    public data object Clear : MessageValueChange<Nothing>
    public data class Set<T>(val value: T) : MessageValueChange<T>
}

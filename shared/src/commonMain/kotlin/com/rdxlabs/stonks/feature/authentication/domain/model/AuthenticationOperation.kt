package com.rdxlabs.stonks.feature.authentication.domain.model

public class AuthenticationOperation internal constructor(
    public val generation: Long,
    private val isGenerationCurrent: (Long) -> Boolean,
) {
    public val isCurrent: Boolean
        get() = isGenerationCurrent(generation)

    public fun commit(action: () -> Unit): Boolean {
        if (!isCurrent) return false
        action()
        return true
    }
}

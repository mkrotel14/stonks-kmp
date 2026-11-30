package com.rdxlabs.stonks.feature.authentication.domain.model

public class AuthenticationOperationController {
    private var generation: Long = 0
    private var disposed: Boolean = false

    public fun begin(): AuthenticationOperation {
        generation += 1
        val operationGeneration = generation
        return AuthenticationOperation(operationGeneration) { candidate ->
            !disposed && candidate == generation
        }
    }

    public fun invalidate() {
        generation += 1
    }

    public fun dispose() {
        if (disposed) return
        disposed = true
        invalidate()
    }
}

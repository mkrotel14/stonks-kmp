package com.rdxlabs.stonks.feature.authentication.domain.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthenticationOperationControllerTest {
    @Test
    fun beginningANewOperationInvalidatesEarlierPresentationWork() {
        val controller = AuthenticationOperationController()
        val first = controller.begin()
        var committed = false

        val second = controller.begin()

        assertFalse(first.isCurrent)
        assertFalse(first.commit { committed = true })
        assertFalse(committed)
        assertTrue(second.commit { committed = true })
        assertTrue(committed)
    }

    @Test
    fun invalidationAndDisposalPreventLateCommits() {
        val controller = AuthenticationOperationController()
        val invalidated = controller.begin()
        controller.invalidate()
        assertFalse(invalidated.isCurrent)

        val disposed = controller.begin()
        controller.dispose()
        assertFalse(disposed.isCurrent)
        assertFalse(controller.begin().isCurrent)
    }
}

package com.sameerasw.essentials.island.remote

import org.junit.Assert.*
import org.junit.Test

class RemoteSurfaceLifetimeTest {
    @Test
    fun replacingOrReleasingSurfaceInvalidatesCallbacksAndTaps() {
        val lifetime = RemoteSurfaceLifetime()
        lifetime.reset()
        val generation = lifetime.generation
        val request = lifetime.beginRequest()
        assertTrue(lifetime.isLatest(generation, request))
        lifetime.reset()
        assertFalse(lifetime.isCurrent(generation))
        assertFalse(lifetime.isLatest(generation, request))
        assertTrue(lifetime.isLatest(lifetime.generation, lifetime.beginRequest()))
    }

    @Test
    fun retryRejectsLateResponsesFromEarlierAttempts() {
        val lifetime = RemoteSurfaceLifetime()
        val generation = lifetime.generation
        val first = lifetime.beginRequest()
        val second = lifetime.beginRequest()
        assertFalse(lifetime.isLatest(generation, first))
        assertTrue(lifetime.isLatest(generation, second))
    }

    @Test
    fun unavailableHostAndUnansweredRequestsBothHaveLimits() {
        val lifetime = RemoteSurfaceLifetime(maxRequests = 2, maxNotReady = 3)
        repeat(3) { assertTrue(lifetime.canAttempt); lifetime.recordNotReady() }
        assertFalse(lifetime.canAttempt)
        lifetime.reset()
        repeat(2) { assertTrue(lifetime.canAttempt); lifetime.beginRequest() }
        assertFalse(lifetime.canAttempt)
        lifetime.reset()
        assertTrue(lifetime.canAttempt)
    }

    @Test
    fun successfulReadinessRestartsTheNotReadyCounter() {
        val lifetime = RemoteSurfaceLifetime(maxRequests = 3, maxNotReady = 2)
        lifetime.recordNotReady()
        lifetime.beginRequest()
        lifetime.recordNotReady()
        assertTrue(lifetime.canAttempt)
    }
}

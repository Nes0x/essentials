package com.sameerasw.essentials.island.remote

/** Tracks request generations on the main thread; never accept a result from a previous surface. */
internal class RemoteSurfaceLifetime(
    private val maxRequests: Int = 8,
    private val maxNotReady: Int = 40,
) {
    var generation: Long = 0
        private set
    private var requests = 0
    private var notReady = 0

    val canAttempt: Boolean get() = requests < maxRequests && notReady < maxNotReady

    fun reset() {
        generation++
        requests = 0
        notReady = 0
    }

    fun recordNotReady() {
        notReady++
    }

    fun beginRequest(): Int {
        notReady = 0
        return ++requests
    }

    fun isCurrent(expectedGeneration: Long): Boolean = generation == expectedGeneration

    fun isLatest(expectedGeneration: Long, requestId: Int): Boolean =
        isCurrent(expectedGeneration) && requests == requestId
}

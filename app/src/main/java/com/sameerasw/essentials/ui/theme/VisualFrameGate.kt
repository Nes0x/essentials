package com.sameerasw.essentials.ui.theme

/** Throttle decorative drawing only, never layout, gestures or navigation. */
internal class VisualFrameGate(maxFps: Int) {
    private val interval = if (maxFps > 0) 1_000_000_000L / maxFps else 0L
    private var last: Long? = null

    fun accept(now: Long): Boolean {
        val previous = last
        // Small tolerance allows 30 FPS on displays whose 2/4-frame intervals
        // round down by a few nanoseconds. A resumed clock starts a new epoch.
        if (previous == null || now < previous || interval == 0L || now - previous >= interval - 500_000L) {
            last = now
            return true
        }
        return false
    }
}

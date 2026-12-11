package com.sameerasw.essentials.island.plugins.notifications

/** Monotonic time only. A replacement message during a hold gets its full duration on release. */
internal class PopupCountdown {
    private var deadline: Long? = null
    private var remaining: Long? = null
    var held = false
        private set

    fun start(now: Long, duration: Long): Long? {
        remaining = if (held) duration else null
        deadline = if (held) null else now + duration
        return if (held) null else duration
    }

    fun pause(now: Long) {
        if (held) return
        held = true
        remaining = deadline?.let { (it - now).coerceAtLeast(0L) }
        deadline = null
    }

    fun resume(now: Long): Long? {
        if (!held) return null
        held = false
        return remaining?.let { start(now, it) }
    }

    fun cancel() {
        deadline = null
        remaining = null
    }
}

internal fun popupDuration(defaultMs: Long, appMs: Long?, otpMs: Long?): Long =
    otpMs ?: appMs?.takeIf { it in 2_000L..60_000L } ?: defaultMs

internal fun hideInFullscreen(fullscreen: Boolean, keepVisible: Boolean, holdingNotification: Boolean) =
    fullscreen && !keepVisible && !holdingNotification

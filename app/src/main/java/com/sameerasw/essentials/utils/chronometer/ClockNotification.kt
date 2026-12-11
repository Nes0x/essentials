package com.sameerasw.essentials.utils.chronometer

/** DeskClock can put the running counter only in its RemoteViews, without chronometer extras. */
internal object ClockNotification {
    private val clockPackages = setOf(
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.motorola.clock",
        "com.motorola.deskclock",
    )

    private val resumeActions = setOf("resume", "continue", "start", "wznów", "kontynuuj", "uruchom")

    fun isCounter(packageName: String, channelId: String?, stopwatchCategory: Boolean): Boolean {
        if (stopwatchCategory) return true
        if (packageName !in clockPackages) return false
        val channel = channelId.orEmpty().lowercase()
        return channel.startsWith("stopwatch") || channel.startsWith("timer")
    }

    fun epochBase(baseElapsed: Long, nowElapsed: Long, nowEpoch: Long): Long =
        nowEpoch + (baseElapsed - nowElapsed)

    fun isRunning(started: Boolean?, actionTitles: Iterable<String>): Boolean {
        if (started != null) return started
        return actionTitles.none {
            it.trim().lowercase() in resumeActions
        }
    }
}

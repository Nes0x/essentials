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

    enum class Kind { Stopwatch, Timer }

    private val clockPattern = Regex("""(\p{Nd}{1,3}):(\p{Nd}{2})(?::(\p{Nd}{2}))?(?:[.,](\p{Nd}{1,3}))?""")
    private val activeActions = resumeActions + setOf("pause", "lap", "wstrzymaj", "pauza", "okrążenie")

    fun isKnownPackage(packageName: String): Boolean = packageName in clockPackages

    fun isAlarmChannel(channelId: String?): Boolean = "alarm" in channelId.orEmpty().lowercase()

    fun kind(packageName: String, channelId: String?, stopwatchCategory: Boolean, actionTitles: Iterable<String>): Kind? {
        if (stopwatchCategory) return Kind.Stopwatch
        if (!isKnownPackage(packageName) || isAlarmChannel(channelId)) return null
        val channel = channelId.orEmpty().lowercase()
        val actions = actionTitles.map { it.trim().lowercase() }
        return when {
            "stopwatch" in channel || actions.any { it == "lap" || it == "okrążenie" } -> Kind.Stopwatch
            "timer" in channel || actions.any { it.startsWith("+1 min") || it == "add 1 minute" } -> Kind.Timer
            else -> null
        }
    }

    fun hasCounterAction(actionTitles: Iterable<String>): Boolean =
        actionTitles.any { it.trim().lowercase() in activeActions }

    fun durationMillis(text: CharSequence): Long? {
        val match = clockPattern.matchEntire(text.trim()) ?: return null
        val (first, second, third, fraction) = match.destructured
        fun number(digits: String): Long = digits.fold(0L) { acc, digit -> acc * 10 + digit.digitToInt() }
        val middle = number(second)
        val last = number(third)
        if (middle > 59 || last > 59) return null
        val seconds = if (third.isEmpty()) number(first) * 60 + middle
            else number(first) * 3600 + middle * 60 + last
        return seconds * 1000L + number(fraction.padEnd(3, '0'))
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

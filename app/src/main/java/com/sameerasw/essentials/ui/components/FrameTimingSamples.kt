package com.sameerasw.essentials.ui.components

import kotlin.math.ceil

internal data class FrameTimingReport(
    val frames: Int,
    val medianMs: Double,
    val p95Ms: Double,
    val measuredDeadlines: Int,
    val missedDeadlines: Int,
    val omitted: Int,
)

internal class FrameTimingSamples(private val capacity: Int = 2400) {
    private val durations = ArrayList<Long>()
    private var deadlines = 0
    private var missed = 0
    private var omitted = 0

    fun record(durationNanos: Long, deadlineNanos: Long, dropped: Int) {
        omitted += dropped.coerceAtLeast(0)
        if (durationNanos < 0 || durations.size >= capacity) {
            omitted++
            return
        }
        durations.add(durationNanos)
        if (deadlineNanos > 0) {
            deadlines++
            if (durationNanos >= deadlineNanos) missed++
        }
    }

    fun report(): FrameTimingReport {
        val sorted = durations.sorted()
        fun percentile(p: Double): Double =
            if (sorted.isEmpty()) 0.0 else sorted[(ceil(sorted.size * p).toInt() - 1).coerceIn(sorted.indices)] / 1_000_000.0
        return FrameTimingReport(sorted.size, percentile(0.5), percentile(0.95), deadlines, missed, omitted)
    }
}

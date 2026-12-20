package com.sameerasw.essentials.island.service

import kotlin.math.roundToInt

internal data class NotificationEdgeFrame(val width: Int, val height: Int, val top: Int)

/** Screen-relative bounds, before WindowManager decides whether it owns the gesture. */
internal fun notificationEdgeFrame(
    screenWidth: Int,
    edgePercent: Int,
    statusBarTop: Int,
    minHeight: Int,
    belowStatusBar: Boolean,
): NotificationEdgeFrame? {
    val width = (screenWidth * (edgePercent.coerceIn(0, 100) / 100f)).roundToInt()
    if (width <= 0) return null
    val bar = statusBarTop.coerceAtLeast(0)
    val band = minHeight.coerceAtLeast(1)
    return if (belowStatusBar) {
        NotificationEdgeFrame(width, band, bar)
    } else {
        NotificationEdgeFrame(width, maxOf(bar, band), 0)
    }
}

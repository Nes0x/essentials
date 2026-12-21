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

internal data class EdgeRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

internal fun NotificationEdgeFrame.zone(screenWidth: Int, right: Boolean): EdgeRect {
    val left = if (right) screenWidth - width else 0
    return EdgeRect(left, top, left + width, top + height)
}

internal enum class EdgePiece { TOP, LEFT, RIGHT, BOTTOM }

internal fun edgePieces(zone: EdgeRect, island: EdgeRect?): Map<EdgePiece, EdgeRect> {
    if (island == null) return mapOf(EdgePiece.TOP to zone)
    val left = maxOf(zone.left, island.left)
    val top = maxOf(zone.top, island.top)
    val right = minOf(zone.right, island.right)
    val bottom = minOf(zone.bottom, island.bottom)
    if (left >= right || top >= bottom) return mapOf(EdgePiece.TOP to zone)
    return mapOf(
        EdgePiece.TOP to EdgeRect(zone.left, zone.top, zone.right, top),
        EdgePiece.LEFT to EdgeRect(zone.left, top, left, bottom),
        EdgePiece.RIGHT to EdgeRect(right, top, zone.right, bottom),
        EdgePiece.BOTTOM to EdgeRect(zone.left, bottom, zone.right, zone.bottom),
    ).filterValues { it.width > 0 && it.height > 0 }
}

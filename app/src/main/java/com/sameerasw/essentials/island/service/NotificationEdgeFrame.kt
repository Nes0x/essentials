package com.sameerasw.essentials.island.service

import com.sameerasw.essentials.island.model.NotificationEdgeStart
import kotlin.math.abs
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

/** An icon can extend below the strip but must start on its configured side and not above it. */
internal fun EdgeRect?.acceptsNotificationIconPull(x: Float, y: Float): Boolean =
    this != null && x >= left && x < right && y.isFinite() && y >= top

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

/** When the two gesture targets meet, the real island owns its visible bounds, not its padding. */
internal fun islandTouchBounds(island: EdgeRect, padding: Int, notificationZone: EdgeRect?): EdgeRect {
    val padded = EdgeRect(island.left - padding, island.top - padding, island.right + padding, island.bottom + padding)
    if (notificationZone == null) return padded
    val left = maxOf(padded.left, notificationZone.left)
    val top = maxOf(padded.top, notificationZone.top)
    val right = minOf(padded.right, notificationZone.right)
    val bottom = minOf(padded.bottom, notificationZone.bottom)
    val paddingOverlaps = left < right && top < bottom &&
        (left < island.left || top < island.top || right > island.right || bottom > island.bottom)
    return if (paddingOverlaps) island else padded
}

/** Some Android versions do not dispatch transient bar visibility as a window inset. */
internal fun statusBarAllowsNotificationEdge(insetsVisible: Boolean?, systemBarVisible: Boolean): Boolean =
    insetsVisible == true || systemBarVisible

internal enum class NotificationEdgeMode {
    OFF, PASS_THROUGH, ARMED
}

internal fun notificationEdgeMode(
    enabled: Boolean,
    insetsVisible: Boolean?,
    systemBarVisible: Boolean,
    belowStatusBar: Boolean = false,
    landscape: Boolean = false,
): NotificationEdgeMode =
    when {
        !enabled -> NotificationEdgeMode.OFF
        // Landscape pulls are ready even while Android is revealing its bars.
        landscape || belowStatusBar || statusBarAllowsNotificationEdge(insetsVisible, systemBarVisible) -> NotificationEdgeMode.ARMED
        else -> NotificationEdgeMode.PASS_THROUGH
    }

internal enum class EdgeDrag { WAIT, OPEN, CANCEL }

/** Don't let slight diagonal movement make an otherwise downward pull stop tracking. */
internal fun notificationEdgeDrag(dx: Float, dy: Float, openDistance: Float): EdgeDrag = when {
    dy >= openDistance && dy > abs(dx) -> EdgeDrag.OPEN
    dy <= -openDistance || abs(dx) >= openDistance && abs(dx) > abs(dy) * 1.5f -> EdgeDrag.CANCEL
    else -> EdgeDrag.WAIT
}

/** Keep the same touch window while the native bar animates in or out. */
internal fun EdgeRect.withLandscapeAutoTop(start: NotificationEdgeStart, landscape: Boolean) =
    if (start == NotificationEdgeStart.AUTO && landscape) copy(top = 0) else this

internal fun notificationEdgeOpenDistance(density: Float, touchSlop: Float, longPull: Boolean): Float =
    maxOf(2 * touchSlop, (if (longPull) 72 else 24) * density)

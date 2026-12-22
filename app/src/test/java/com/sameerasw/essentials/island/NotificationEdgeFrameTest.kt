package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.NotificationEdgeStart
import com.sameerasw.essentials.island.service.withLandscapeAutoTop
import com.sameerasw.essentials.island.service.notificationEdgeOpenDistance
import com.sameerasw.essentials.utils.isStatusBarFrame
import com.sameerasw.essentials.island.service.EdgeDrag
import com.sameerasw.essentials.island.service.acceptsNotificationIconPull
import com.sameerasw.essentials.island.service.islandTouchBounds
import com.sameerasw.essentials.island.service.notificationEdgeDrag
import com.sameerasw.essentials.island.service.EdgePiece
import com.sameerasw.essentials.island.service.EdgeRect
import com.sameerasw.essentials.island.service.edgePieces
import com.sameerasw.essentials.island.service.zone
import com.sameerasw.essentials.island.service.NotificationEdgeFrame
import com.sameerasw.essentials.island.service.NotificationEdgeMode
import com.sameerasw.essentials.island.service.notificationEdgeMode
import com.sameerasw.essentials.island.service.notificationEdgeFrame
import com.sameerasw.essentials.island.service.statusBarAllowsNotificationEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationEdgeFrameTest {
    @Test fun autoLandscapeArmsBeforeRevealWithoutTakingTheOtherSide() {
        for (right in listOf(false, true)) {
            val strip = notificationEdgeFrame(2400, 40, 72, 48, true)!!.zone(2400, right)
            val zone = strip.withLandscapeAutoTop(NotificationEdgeStart.AUTO, landscape = true)
            val x = if (right) 2200f else 200f
            assertEquals(NotificationEdgeMode.ARMED, notificationEdgeMode(true, false, false, landscape = true))
            assertTrue(zone.acceptsNotificationIconPull(x, 0f))
            assertTrue(zone.acceptsNotificationIconPull(x, 80f))
            assertFalse(zone.acceptsNotificationIconPull(2400f - x, 0f))
            assertEquals(strip.bottom, zone.bottom)
        }
    }

    @Test fun shortRevealDoesNotOpenPanelButTheSamePullAfterRevealDoes() {
        val hiddenStart = notificationEdgeOpenDistance(density = 2f, touchSlop = 16f, longPull = true)
        val visibleStart = notificationEdgeOpenDistance(density = 2f, touchSlop = 16f, longPull = false)
        assertEquals(EdgeDrag.WAIT, notificationEdgeDrag(2f, 60f, hiddenStart))
        assertEquals(EdgeDrag.OPEN, notificationEdgeDrag(2f, 60f, visibleStart))
        assertEquals(EdgeDrag.OPEN, notificationEdgeDrag(2f, 150f, hiddenStart))
        assertEquals(EdgeDrag.CANCEL, notificationEdgeDrag(160f, 12f, hiddenStart))
    }

    @Test fun explicitBelowBarAndPortraitDoNotExtendToTop() {
        val strip = EdgeRect(0, 72, 600, 120)
        assertEquals(strip, strip.withLandscapeAutoTop(NotificationEdgeStart.BELOW, true))
        assertEquals(strip, strip.withLandscapeAutoTop(NotificationEdgeStart.AUTO, false))
        assertFalse(isStatusBarFrame(0, 1080, 2400))
        assertFalse(isStatusBarFrame(30, 60, 2400))
        assertFalse(isStatusBarFrame(-72, 0, 2400))
        assertTrue(isStatusBarFrame(-71, 1, 2400))
    }

    @Test fun configuredZoneStaysInPassThroughUntilARealBarAppears() {
        fun mode(native: Boolean?, observed: Boolean) = notificationEdgeMode(true, native, observed)

        assertEquals(NotificationEdgeMode.PASS_THROUGH, mode(null, false))
        assertEquals(NotificationEdgeMode.PASS_THROUGH, mode(false, false))
        assertEquals(NotificationEdgeMode.ARMED, mode(false, true))
        assertEquals(NotificationEdgeMode.ARMED, mode(true, false))
        assertEquals(NotificationEdgeMode.PASS_THROUGH, mode(false, false))
        assertEquals(NotificationEdgeMode.OFF, notificationEdgeMode(false, true, true))
    }

    @Test fun separatedRegionIsReadyBeforeTheBarAppearsAndMirrorsUserChoice() {
        assertEquals(NotificationEdgeMode.ARMED, notificationEdgeMode(true, false, false, belowStatusBar = true))
        assertEquals(NotificationEdgeMode.ARMED, notificationEdgeMode(true, true, true, belowStatusBar = true))
        assertEquals(NotificationEdgeMode.OFF, notificationEdgeMode(false, false, false, belowStatusBar = true))

        val barBottom = 96
        val frame = notificationEdgeFrame(1080, 50, barBottom, 36, true)!!
        val left = frame.zone(1080, right = false)
        val right = frame.zone(1080, right = true)
        val island = EdgeRect(400, 90, 680, 125)
        assertEquals(EdgeRect(0, barBottom, 540, 132), left)
        assertEquals(EdgeRect(540, barBottom, 1080, 132), right)
        assertFalse(left.acceptsNotificationIconPull(100f, 0f))
        assertFalse(left.acceptsNotificationIconPull(900f, 100f))
        assertFalse(right.acceptsNotificationIconPull(100f, 100f))
        assertTrue(edgePieces(left, island).values.none {
            it.left < island.right && it.right > island.left && it.top < island.bottom && it.bottom > island.top
        })
    }

    @Test fun hiddenAndUnknownBarsLeaveTheFirstSwipeToAndroid() {
        assertFalse(statusBarAllowsNotificationEdge(insetsVisible = false, systemBarVisible = false))
        assertFalse(statusBarAllowsNotificationEdge(insetsVisible = null, systemBarVisible = false))
    }

    @Test fun observedTransientBarEnablesTheNextSwipeAndHidingReturnsItToAndroid() {
        assertTrue(statusBarAllowsNotificationEdge(insetsVisible = false, systemBarVisible = true))
        assertFalse(statusBarAllowsNotificationEdge(insetsVisible = false, systemBarVisible = false))
        assertTrue(statusBarAllowsNotificationEdge(insetsVisible = true, systemBarVisible = false))
    }

    @Test fun statusBarModeCoversTheMeasuredBarOnTheChosenPartOfTheScreen() {
        assertEquals(NotificationEdgeFrame(540, 96, 0), notificationEdgeFrame(1080, 50, 96, 36, false))
    }

    @Test fun belowBarModeStartsBelowTheInsetAndDoesNotCoverTheBar() {
        assertEquals(NotificationEdgeFrame(1080, 36, 96), notificationEdgeFrame(1080, 100, 96, 36, true))
    }

    @Test fun smallInsetsStillAllowANarrowStripAndOffHasNoWindow() {
        assertEquals(NotificationEdgeFrame(432, 36, 0), notificationEdgeFrame(1080, 40, 0, 36, false))
        assertNull(notificationEdgeFrame(1080, 0, 96, 36, false))
        assertNull(notificationEdgeFrame(0, 50, 96, 36, false))
    }

    @Test fun visibleIslandKeepsItsTouchesWithoutRemovingSpaceAbove() {
        val zone = EdgeRect(0, 0, 100, 40)
        val pill = EdgeRect(40, 10, 70, 30)
        assertEquals(
            mapOf(
                EdgePiece.TOP to EdgeRect(0, 0, 100, 10),
                EdgePiece.LEFT to EdgeRect(0, 10, 40, 30),
                EdgePiece.RIGHT to EdgeRect(70, 10, 100, 30),
                EdgePiece.BOTTOM to EdgeRect(0, 30, 100, 40),
            ),
            edgePieces(zone, pill),
        )
    }

    @Test fun rightBelowBarRegionOnlyLosesOverlappingPixels() {
        val zone = NotificationEdgeFrame(40, 10, 20).zone(100, right = true)
        assertEquals(EdgeRect(60, 20, 100, 30), zone)
        assertEquals(
            mapOf(EdgePiece.BOTTOM to EdgeRect(60, 25, 100, 30)),
            edgePieces(zone, EdgeRect(30, 10, 110, 25)),
        )
        assertEquals(mapOf(EdgePiece.TOP to zone), edgePieces(zone, EdgeRect(0, 0, 59, 50)))
        assertEquals(emptyMap<EdgePiece, EdgeRect>(), edgePieces(zone, EdgeRect(0, 0, 100, 50)))
    }

    @Test fun paddingDoesNotCoverTheSwipeAreaAboveAPill() {
        val zone = EdgeRect(0, 0, 100, 25)
        val pill = EdgeRect(35, 18, 60, 38)
        assertEquals(pill, islandTouchBounds(pill, padding = 12, notificationZone = zone))
        assertEquals(EdgeRect(0, 0, 100, 18), edgePieces(zone, pill)[EdgePiece.TOP])
        // Even when the pill is below the swipe area, its padding used to overlap it.
        val below = pill.copy(top = 30)
        assertEquals(below, islandTouchBounds(below, padding = 12, notificationZone = zone))
    }

    @Test fun islandTouchPaddingRemainsWhenThereIsNoOverlappingGestureZone() {
        val pill = EdgeRect(35, 18, 60, 38)
        val padded = EdgeRect(27, 10, 68, 46)
        assertEquals(padded, islandTouchBounds(pill, padding = 8, notificationZone = null))
        assertEquals(padded, islandTouchBounds(pill, padding = 8, notificationZone = EdgeRect(40, 20, 50, 30)))
        assertEquals(padded, islandTouchBounds(pill, padding = 8, notificationZone = EdgeRect(75, 0, 100, 45)))
    }

    @Test fun iconPullKeepsSelectedWidthAndBelowBarBoundary() {
        val belowRight = EdgeRect(60, 20, 100, 30)
        assertTrue(belowRight.acceptsNotificationIconPull(65f, 20f))
        assertTrue(belowRight.acceptsNotificationIconPull(65f, 32f))
        assertFalse(belowRight.acceptsNotificationIconPull(59f, 25f))
        assertFalse(belowRight.acceptsNotificationIconPull(100f, 25f))
        assertFalse(belowRight.acceptsNotificationIconPull(65f, 19f))
        assertFalse(null.acceptsNotificationIconPull(65f, 25f))
    }

    @Test fun diagonalStartCanBecomeADownwardPullButHorizontalAndReverseGesturesCannot() {
        assertEquals(EdgeDrag.WAIT, notificationEdgeDrag(dx = 12f, dy = 9f, openDistance = 24f))
        assertEquals(EdgeDrag.OPEN, notificationEdgeDrag(dx = 14f, dy = 28f, openDistance = 24f))
        assertEquals(EdgeDrag.CANCEL, notificationEdgeDrag(dx = -35f, dy = 12f, openDistance = 24f))
        assertEquals(EdgeDrag.CANCEL, notificationEdgeDrag(dx = 0f, dy = -28f, openDistance = 24f))
        assertEquals(EdgeDrag.WAIT, notificationEdgeDrag(dx = 0f, dy = 0f, openDistance = 24f))
    }
}

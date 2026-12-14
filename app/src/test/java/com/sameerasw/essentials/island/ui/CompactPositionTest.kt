package com.sameerasw.essentials.island.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactPositionTest {
    @Test fun collapseMeetsCompactPositionWithAndWithoutNotifications() {
        for (balance in listOf(0f, 1f)) for (side in listOf(0f, 1f)) for (bubble in listOf(0f, 1f)) {
            fun offset(progress: Float) = compactOffsetPx(-48f, progress, 80f, bubble * progress, side, balance)
            val expected = if (balance == 0f) -24f else if (side == 0f) 40f * bubble else -40f * bubble
            assertEquals(0f, offset(compactReveal(0f)), 0.001f)
            assertEquals(expected / 2, offset(compactReveal(0.45f)), 0.001f)
            assertEquals(expected, offset(compactReveal(0.99f)), 0.001f)
            assertEquals(offset(1f), offset(compactReveal(1f)), 0.001f)
        }
    }

    @Test fun switchingBalanceInterpolatesSignedOffsetsWithoutMirroringTheOldWidth() {
        fun offset(balance: Float) = compactOffsetPx(24f, 1f, 80f, 1f, 1f, balance)
        assertEquals(-40f, offset(1f), 0.001f)
        assertEquals(-14f, offset(0.5f), 0.001f)
        assertEquals(12f, offset(0f), 0.001f)
    }
    @Test fun notificationPillKeepsCompactPhysicalOrderOnBothSidesAndInline() {
        val order = listOf("twitter", "messenger")
        for (direction in listOf(-1, 0, 1)) for (right in listOf(false, true)) for (separate in listOf(false, true)) {
            val compactMirrored = separate && direction == 0 && right
            val compact = if (compactMirrored) order else order.reversed()
            val reversed = compactNotificationStackReversed(direction, right, separate)
            val expanded = if (reversed) order.reversed() else order
            assertEquals(compact, expanded)
            assertEquals(compact.indexOf("twitter"), expanded.indexOf("twitter"))
            assertEquals(reversed, notificationStackSwipeForward(1f, reversed))
            assertEquals(!reversed, notificationStackSwipeForward(-1f, reversed))
        }
    }

    @Test fun selectingAnIconDoesNotScrollAStackThatAlreadyFits() {
        assertEquals(0, notificationCarouselTarget(0, 2))
        assertEquals(0, notificationCarouselTarget(1, 2))
        assertEquals(0, notificationCarouselTarget(4, 5))
        assertEquals(6, notificationCarouselTarget(6, 8))
    }

}

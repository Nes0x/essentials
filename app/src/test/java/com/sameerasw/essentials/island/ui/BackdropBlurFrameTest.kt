package com.sameerasw.essentials.island.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackdropBlurFrameTest {
    private val frame = IslandVisualFrame(
        bounds = Rect(10.1f, 20.1f, 110.1f, 60.1f),
        cornerRadius = 12f,
        alpha = 1f,
        pulse = 0f,
        cameraCenter = Offset.Zero,
        cameraRadius = 0f,
        bottomCornerRadius = 8f,
    )

    @Test
    fun unrelatedAnimationAndSubpixelMovementDoNotChangeDrawableState() {
        val original = BackdropBlurFrame.from(frame, 40.1f)
        val next = BackdropBlurFrame.from(
            frame.copy(bounds = Rect(10.2f, 20.2f, 110.2f, 60.2f), pulse = 1f, alpha = 0.5f),
            40.2f,
        )
        assertEquals(original, next)
        assertEquals(IntRect(10, 20, 110, 60), next.bounds)
        assertEquals(40, next.radius)
        assertEquals(8f, next.bottomCorner)
    }

    @Test
    fun geometryRadiusAndCornersRemainResponsive() {
        val original = BackdropBlurFrame.from(frame, 40f)
        assertNotEquals(original, BackdropBlurFrame.from(frame, 41f))
        assertNotEquals(original, BackdropBlurFrame.from(frame.copy(bottomCornerRadius = 9f), 40f))
        assertNotEquals(original, BackdropBlurFrame.from(frame.copy(bounds = Rect(10f, 20f, 112f, 60f)), 40f))
    }

    @Test
    fun hiddenOrEmptyFrameDisablesBlurAndVisibleFrameRestoresIt() {
        for (hidden in listOf(frame.copy(alpha = 0f), frame.copy(bounds = Rect.Zero))) {
            val state = BackdropBlurFrame.from(hidden, 40f)
            assertEquals(0, state.radius)
            assertEquals(0, state.alpha)
        }
        assertEquals(40, BackdropBlurFrame.from(frame, 40f).radius)
        assertEquals(255, BackdropBlurFrame.from(frame, 40f).alpha)
    }
}

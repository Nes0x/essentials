package com.sameerasw.essentials.ui.modifiers

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollBlurMathTest {
    @Test fun listAndPagerPositionsStayContinuousAcrossIndexChanges() {
        assertEquals(10f, ScrollBlurPosition(2, 5f, 80f).deltaFrom(ScrollBlurPosition(1, 75f, 80f)), 0f)
        assertEquals(20f, ScrollBlurPosition(1, -190f, 400f).deltaFrom(ScrollBlurPosition(0, 190f, 400f)), 0f)
    }

    @Test fun velocityIsBoundedAndSettles() {
        assertEquals(1.95f, ScrollBlurMath.velocity(0f, 1000f, 16f, true), 0.0001f)
        assertEquals(-1.95f, ScrollBlurMath.velocity(0f, -1000f, 16f, true), 0.0001f)
        assertEquals(0.45f, ScrollBlurMath.velocity(1f, 0f, 16f, false), 0.0001f)
        assertEquals(0f, ScrollBlurMath.velocity(0.01f, 0f, 16f, false), 0f)
        assertEquals(0f, ScrollBlurMath.velocity(1f, 1000f, 200f, true), 0f)
        assertEquals(0f, ScrollBlurMath.velocity(1f, Float.NaN, 16f, true), 0f)
    }
}

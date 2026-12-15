package com.sameerasw.essentials.island.plugins.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressiveFeatherTest {
    @Test
    fun radiusIsZeroAtRestAndBoundedDuringPulse() {
        assertEquals(0f, ProgressiveFeather.radius(32f, 0f), 0f)
        assertEquals(16f, ProgressiveFeather.radius(32f, 0.5f), 0f)
        assertEquals(32f, ProgressiveFeather.radius(32f, 2f), 0f)
        assertEquals(0f, ProgressiveFeather.radius(32f, -1f), 0f)
        assertEquals(0f, ProgressiveFeather.radius(32f, Float.NaN), 0f)
        assertEquals(0f, ProgressiveFeather.radius(Float.NaN, 1f), 0f)
    }

    @Test
    fun ringOpacityIsMonotonicAndReturnsToOriginalAtRest() {
        val alphas = ProgressiveFeather.ringAlphas
        assertEquals(6, alphas.size)
        assertTrue(alphas.all { it in 0..255 })
        assertTrue(alphas.zipWithNext().all { (outer, inner) -> outer < inner })
        assertTrue(alphas.all { ProgressiveFeather.ringAlpha(it, 1f, 0f) == 255 })
        assertTrue(alphas.all { ProgressiveFeather.ringAlpha(it, 0f, 1f) == 255 })
        assertEquals(12, ProgressiveFeather.ringAlpha(12, 1f, 1f))
        assertTrue(ProgressiveFeather.ringAlpha(12, ProgressiveFeather.DEFAULT_STRENGTH, 1f) < 70)
        assertEquals(255, ProgressiveFeather.ringAlpha(12, 1f, Float.NaN))
        assertTrue(ProgressiveFeather.ringAlpha(12, 0.5f, 1f) > ProgressiveFeather.ringAlpha(12, 1f, 1f))
    }

    @Test
    fun smallSurfacesRetainAnUnchangedCore() {
        assertEquals(7f, ProgressiveFeather.depth(32f, 1f, 80f, 20f), 0.001f)
        assertEquals(2.5f, ProgressiveFeather.depth(32f, 1f, 10f, 100f), 0.001f)
        assertEquals(0f, ProgressiveFeather.depth(32f, 1f, 0f, 100f), 0f)
        assertEquals(0f, ProgressiveFeather.depth(32f, 1f, Float.NaN, 100f), 0f)
        assertEquals(18f, ProgressiveFeather.depth(18f, 1f, 200f, 100f), 0f)
    }

    @Test
    fun importedPreferencesAreNormalized() {
        assertEquals(0f, ProgressiveFeather.strength(-1f), 0f)
        assertEquals(1f, ProgressiveFeather.strength(3f), 0f)
        assertEquals(ProgressiveFeather.DEFAULT_STRENGTH, ProgressiveFeather.strength(Float.NaN), 0f)
        assertEquals(6f, ProgressiveFeather.reachDp(0f), 0f)
        assertEquals(32f, ProgressiveFeather.reachDp(100f), 0f)
        assertEquals(18f, ProgressiveFeather.reachDp(Float.POSITIVE_INFINITY), 0f)
    }
}

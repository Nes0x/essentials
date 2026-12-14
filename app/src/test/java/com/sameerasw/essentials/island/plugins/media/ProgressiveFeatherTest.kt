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
    fun featherFadesOutwardWithBoundedDrawCount() {
        val layers = ProgressiveFeather.layers
        assertEquals(4, layers.size)
        assertTrue(layers.all { it.widthFraction in 0f..1f && it.alpha in 1..255 })
        assertTrue(layers.zipWithNext().all { (outer, inner) ->
            outer.widthFraction > inner.widthFraction && outer.alpha < inner.alpha
        })
    }
}

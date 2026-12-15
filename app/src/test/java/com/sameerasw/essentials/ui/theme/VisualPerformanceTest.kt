package com.sameerasw.essentials.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualPerformanceTest {
    @Test fun presetsPreserveQualityOptions() {
        assertEquals(1f, VisualPerformancePreset.QUALITY.blurScale, 0f)
        assertTrue(VisualPerformancePreset.QUALITY.exactIslandBlur)
        assertFalse(VisualPerformancePreset.BALANCED.exactIslandBlur)
        assertTrue(VisualPerformancePreset.BALANCED.reducedCost)
        assertEquals(0.25f, VisualPerformancePreset.PERFORMANCE.blurScale, 0f)
        assertTrue(VisualPerformancePreset.PERFORMANCE.lightEdges)
        assertFalse(VisualPerformancePreset.PERFORMANCE.animatedGlow)
    }

    @Test fun presetDisplayReflectsSavedPreferencesAndCustomChanges() {
        VisualPerformancePreset.entries.forEach { preset ->
            assertEquals(
                preset,
                VisualPerformancePreset.fromSettings(
                    preset.blurScale, preset.lightEdges, preset.reducedCost,
                    preset.animatedGlow, preset.exactIslandBlur,
                ),
            )
            assertEquals(
                null,
                VisualPerformancePreset.fromSettings(
                    0.75f, preset.lightEdges, preset.reducedCost,
                    preset.animatedGlow, preset.exactIslandBlur,
                ),
            )
        }
    }

    @Test fun frameGateAcceptsThirtyUpdatesPerSecondOn120Hz() {
        val gate = VisualFrameGate(30)
        val accepted = (0 until 120).count { gate.accept(it * 8_333_333L) }
        assertEquals(30, accepted)
    }

    @Test fun fullQualityDoesNotThrottleAndResetIsSafe() {
        val full = VisualFrameGate(0)
        assertTrue(full.accept(1L))
        assertTrue(full.accept(2L))
        val limited = VisualFrameGate(30)
        assertTrue(limited.accept(100_000_000L))
        assertFalse(limited.accept(110_000_000L))
        assertTrue(limited.accept(1L))
    }
}

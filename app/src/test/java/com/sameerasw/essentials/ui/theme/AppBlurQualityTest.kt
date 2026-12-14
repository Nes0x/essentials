package com.sameerasw.essentials.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppBlurQualityTest {
    @Test
    fun fullQualityRemainsDefaultAndReducedValuesArePreserved() {
        for (scale in listOf(0.25f, 0.5f, 0.75f, 1f)) {
            assertEquals(scale, AppBlurQuality.normalize(scale), 0f)
        }
    }

    @Test
    fun invalidImportedValuesCannotIncreaseRenderingCost() {
        assertEquals(0.25f, AppBlurQuality.normalize(-1f), 0f)
        assertEquals(1f, AppBlurQuality.normalize(5f), 0f)
        assertEquals(1f, AppBlurQuality.normalize(Float.NaN), 0f)
        assertEquals(1f, AppBlurQuality.normalize(Float.POSITIVE_INFINITY), 0f)
    }
}

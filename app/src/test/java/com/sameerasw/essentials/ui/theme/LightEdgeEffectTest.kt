package com.sameerasw.essentials.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LightEdgeEffectTest {
    @Test
    fun optionalGradientFallbackOnlyReplacesEligibleNativeBlur() {
        assertTrue(AppBlurQuality.useNativeEdgeBlur(true, false, true))
        assertFalse(AppBlurQuality.useNativeEdgeBlur(true, true, true))
        assertTrue(AppBlurQuality.useNativeEdgeBlur(true, true, false))
        assertFalse(AppBlurQuality.useNativeEdgeBlur(false, false, true))
        assertFalse(AppBlurQuality.useNativeEdgeBlur(false, true, true))
    }
}

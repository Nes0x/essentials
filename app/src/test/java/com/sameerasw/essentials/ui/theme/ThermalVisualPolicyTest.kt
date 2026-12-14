package com.sameerasw.essentials.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalVisualPolicyTest {
    @Test fun severityHasHysteresis() {
        assertFalse(ThermalVisualPolicy.reduced(false, 2))
        assertTrue(ThermalVisualPolicy.reduced(false, 3))
        assertTrue(ThermalVisualPolicy.reduced(true, 2))
        assertFalse(ThermalVisualPolicy.reduced(true, 1))
        assertFalse(ThermalVisualPolicy.reduced(false, 2))
    }
}

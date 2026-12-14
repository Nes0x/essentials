package com.sameerasw.essentials.ui.theme

internal object ThermalVisualPolicy {
    // Android thermal severity: LIGHT=1, MODERATE=2, SEVERE=3.
    // Hysteresis prevents switching back and forth at the severe threshold.
    fun reduced(previous: Boolean, status: Int): Boolean =
        status >= 3 || (previous && status >= 2)
}

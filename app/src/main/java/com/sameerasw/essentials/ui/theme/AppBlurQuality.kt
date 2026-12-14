package com.sameerasw.essentials.ui.theme

internal object AppBlurQuality {
    fun normalize(scale: Float): Float =
        if (scale.isFinite()) scale.coerceIn(0.25f, 1f) else 1f
}

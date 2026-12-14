package com.sameerasw.essentials.island.plugins.media

/** Bounded outline approximation; no full-surface blur or offscreen layer. */
internal object ProgressiveFeather {
    data class Layer(val widthFraction: Float, val alpha: Int)

    val layers = listOf(
        Layer(1f, 5),
        Layer(0.75f, 8),
        Layer(0.5f, 12),
        Layer(0.25f, 18),
    )

    fun radius(maxPx: Float, pulse: Float): Float =
        if (maxPx.isFinite() && maxPx > 0f && pulse.isFinite()) {
            maxPx * pulse.coerceIn(0f, 1f)
        } else {
            0f
        }
}

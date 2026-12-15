package com.sameerasw.essentials.island.plugins.media

import kotlin.math.min
import kotlin.math.roundToInt

/** Feather the actual silhouette without sampling the surface or allocating an offscreen layer. */
internal object ProgressiveFeather {
    const val DEFAULT_STRENGTH = 0.85f
    const val DEFAULT_REACH_DP = 18f
    const val MIN_REACH_DP = 6f
    const val MAX_REACH_DP = 32f
    const val TOP_INSET_RATIO = 0.12f
    const val SIDE_INSET_RATIO = 0.55f

    // Disjoint rings, ordered from the outer edge to the unchanged core.
    val ringAlphas = listOf(12, 42, 86, 138, 190, 235)

    fun strength(value: Float): Float =
        if (value.isFinite()) value.coerceIn(0f, 1f) else DEFAULT_STRENGTH

    fun reachDp(value: Float): Float =
        if (value.isFinite()) value.coerceIn(MIN_REACH_DP, MAX_REACH_DP) else DEFAULT_REACH_DP

    fun radius(maxPx: Float, pulse: Float): Float =
        if (maxPx.isFinite() && maxPx > 0f && pulse.isFinite()) {
            maxPx * pulse.coerceIn(0f, 1f)
        } else {
            0f
        }

    fun depth(maxPx: Float, pulse: Float, width: Float, height: Float): Float {
        if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f) return 0f
        return radius(min(maxPx, min(width * 0.25f, height * 0.35f)), pulse)
    }

    fun ringAlpha(target: Int, intensity: Float, pulse: Float): Int {
        val activation = if (pulse.isFinite()) pulse.coerceIn(0f, 1f) else 0f
        return (255f - (255 - target.coerceIn(0, 255)) * strength(intensity) * activation)
            .roundToInt().coerceIn(0, 255)
    }
}

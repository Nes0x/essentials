package com.sameerasw.essentials.ui.theme

enum class VisualPerformancePreset(
    val blurScale: Float,
    val lightEdges: Boolean,
    val reducedCost: Boolean,
    val animatedGlow: Boolean,
    val exactIslandBlur: Boolean,
) {
    QUALITY(1f, false, false, true, true),
    BALANCED(0.5f, false, true, true, false),
    PERFORMANCE(0.25f, true, true, false, false);

    companion object {
        /** Match the five saved quality preferences, not transient thermal overrides. */
        fun fromSettings(
            blurScale: Float,
            lightEdges: Boolean,
            reducedCost: Boolean,
            animatedGlow: Boolean,
            exactIslandBlur: Boolean,
        ): VisualPerformancePreset? = entries.firstOrNull {
            it.blurScale == blurScale &&
                it.lightEdges == lightEdges &&
                it.reducedCost == reducedCost &&
                it.animatedGlow == animatedGlow &&
                it.exactIslandBlur == exactIslandBlur
        }
    }
}

package com.sameerasw.essentials.island.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.snap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.sameerasw.essentials.island.model.IslandStage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val ISLAND_CONTENT_SHIFT_DP = 10

/** Shared by the Island and manually opened panels that live in their own window. */
internal fun Modifier.animateIslandSurfaceSize(
    stage: IslandStage,
    alignment: Alignment,
    compactSettled: Boolean = false,
    steadyExpanded: Boolean = false,
    snapSize: Boolean = false,
    finishedListener: ((IntSize, IntSize) -> Unit)? = null,
): Modifier =
    animateContentSize(
        animationSpec = when {
            snapSize -> snap()
            stage == IslandStage.Expanded && steadyExpanded -> IslandMotion.sizeSteady
            stage == IslandStage.Expanded || stage == IslandStage.Line -> IslandMotion.size
            stage == IslandStage.Compact && compactSettled -> IslandMotion.compactSize
            else -> IslandMotion.collapseSize
        },
        alignment = alignment,
        finishedListener = finishedListener,
    )

internal suspend fun animateIslandCollapse(progress: Animatable<Float, AnimationVector1D>) {
    progress.animateTo(1f, IslandMotion.collapseProgress())
}

internal fun islandCollapsedSurfaceSize(
    expanded: IntSize,
    compact: IntSize,
    progress: Float,
    minimum: IntSize,
): IntSize {
    fun size(from: Int, to: Int): Int = if (progress > 0f) (from + (to - from) * progress).roundToInt() else from
    return IntSize(
        size(expanded.width, compact.width).coerceAtLeast(minimum.width),
        size(expanded.height, compact.height).coerceAtLeast(minimum.height),
    )
}

internal fun islandSurfaceGrowth(from: IntSize, target: IntSize, current: IntSize): Float {
    fun axis(start: Int, end: Int, live: Int): Float {
        val delta = end - start
        return if (abs(delta) > 2) ((live - start).toFloat() / delta).coerceIn(0f, 1f) else 1f
    }
    return minOf(axis(from.width, target.width, current.width), axis(from.height, target.height, current.height))
}

internal fun islandContentGrowGate(progress: Float, start: Float, span: Float): Float =
    ((progress - start) / span).coerceIn(0f, 1f)

internal fun islandExpandedContentGrowGate(progress: Float): Float =
    islandContentGrowGate(progress, 0.3f, 0.5f)

internal fun islandExpandedContentCollapseAlpha(progress: Float): Float =
    (1f - progress * 1.6f).coerceIn(0f, 1f)

internal suspend fun animateIslandContentEntrance(
    alpha: Animatable<Float, AnimationVector1D>,
    motion: Animatable<Float, AnimationVector1D>,
    growing: Boolean,
    handOver: Boolean,
) = coroutineScope {
    launch { motion.animateTo(0f, if (growing) IslandMotion.contentSpring() else IslandMotion.collapseFloat()) }
    alpha.animateTo(1f, motionTween(durationMillis = if (growing) 200 else 160, delayMillis = if (handOver) 60 else 0))
}

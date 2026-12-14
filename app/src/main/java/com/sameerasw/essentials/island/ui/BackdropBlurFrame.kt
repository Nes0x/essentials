package com.sameerasw.essentials.island.ui

import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt

/** Only properties actually submitted to the platform blur drawable. */
internal data class BackdropBlurFrame(
    val bounds: IntRect,
    val radius: Int,
    val topCorner: Float,
    val bottomCorner: Float,
    val alpha: Int,
) {
    companion object {
        fun from(frame: IslandVisualFrame, maxRadius: Float): BackdropBlurFrame {
            val b = frame.bounds
            val visible = frame.alpha > 0f && b.width > 0f && b.height > 0f
            return BackdropBlurFrame(
                bounds = IntRect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt()),
                radius = if (visible) maxRadius.roundToInt() else 0,
                topCorner = frame.cornerRadius,
                bottomCorner = frame.bottomCornerRadius,
                alpha = if (visible) 255 else 0,
            )
        }
    }
}

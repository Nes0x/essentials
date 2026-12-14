package com.sameerasw.essentials.ui.modifiers

import kotlin.math.abs

internal data class ScrollBlurPosition(val index: Int, val offset: Float, val indexSize: Float) {
    fun deltaFrom(previous: ScrollBlurPosition): Float =
        (index.toLong() - previous.index.toLong()).toFloat() * indexSize + (offset - previous.offset)
}

internal object ScrollBlurMath {
    fun velocity(previousVelocity: Float, delta: Float, dtMs: Float, scrolling: Boolean): Float {
        if (dtMs !in 1f..100f || !delta.isFinite() || !previousVelocity.isFinite()) return 0f
        if (abs(delta) > 0.1f && scrolling) {
            return previousVelocity * 0.35f + (delta / dtMs).coerceIn(-3f, 3f) * 0.65f
        }
        val decayed = previousVelocity * 0.45f
        return if (abs(decayed) < 0.01f) 0f else decayed
    }
}

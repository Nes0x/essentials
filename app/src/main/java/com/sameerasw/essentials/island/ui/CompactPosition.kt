package com.sameerasw.essentials.island.ui

// The preview and the committed compact layout must meet at the same offset.
internal fun compactReveal(collapse: Float): Float =
    ((collapse - 0.2f) / 0.5f).coerceIn(0f, 1f)

internal fun compactOffsetPx(
    cellDifference: Float,
    compactProgress: Float,
    bubbleExtent: Float,
    bubbleProgress: Float,
    bubbleSide: Float,
    balance: Float,
): Float {
    val natural = cellDifference * compactProgress
    val balanced = bubbleExtent * bubbleProgress * (1f - 2f * bubbleSide)
    return (natural + (balanced - natural) * balance) / 2f
}

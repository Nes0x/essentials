package com.sameerasw.essentials.services

internal enum class BubbleDisposition { SHOW, HUB_ONLY, HIDE }

internal fun bubblePolicy(mode: String?, suppressed: Boolean, unlocked: Boolean) = when {
    suppressed && (mode == "open" || mode == "all") -> BubbleDisposition.HIDE
    mode == "all" && unlocked -> BubbleDisposition.HUB_ONLY
    else -> BubbleDisposition.SHOW
}

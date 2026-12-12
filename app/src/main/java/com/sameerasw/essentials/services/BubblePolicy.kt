package com.sameerasw.essentials.services

import com.sameerasw.essentials.data.repository.ForkNotificationSettings

internal enum class BubbleDisposition { SHOW, HUB_ONLY, HIDE }

internal fun bubblePolicy(mode: String?, suppressed: Boolean, unlocked: Boolean) = when {
    suppressed && (mode == ForkNotificationSettings.OPEN || mode == ForkNotificationSettings.ALL) -> BubbleDisposition.HIDE
    mode == ForkNotificationSettings.ALL && unlocked -> BubbleDisposition.HUB_ONLY
    else -> BubbleDisposition.SHOW
}

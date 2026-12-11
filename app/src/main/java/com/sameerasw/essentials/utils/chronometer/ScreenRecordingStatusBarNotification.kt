package com.sameerasw.essentials.utils.chronometer

import android.app.Notification
import android.service.notification.StatusBarNotification

internal fun StatusBarNotification.isScreenRecordingSession(): Boolean {
    if (!isOngoing || !ScreenRecordingNotification.acceptsPackage(packageName)) return false
    val n = notification
    return ScreenRecordingNotification.matches(
        packageName = packageName,
        channelId = n.channelId,
        tag = tag,
        ongoing = isOngoing,
        title = n.extras?.getCharSequence(Notification.EXTRA_TITLE),
        substituteAppName = n.extras?.getCharSequence("android.substName"),
        actions = n.actions.orEmpty().map { it.title },
    )
}

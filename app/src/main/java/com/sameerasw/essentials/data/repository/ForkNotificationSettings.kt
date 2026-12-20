package com.sameerasw.essentials.data.repository

/** Stable preferences shared by the Island UI, coordinator and notification listener. */
internal object ForkNotificationSettings {
    const val DISPLAY_RULES = "island_display_rules_v1"
    const val BUBBLES = "island_bubbles"
    const val TOUCH_PAUSE = "island_notif_touch_pause"
    const val DURATIONS = "island_notif_durations"
    const val CONVERSATIONS = "island_notif_conversations"
    const val HUB_PANEL = "island_notif_hub_panel"
    const val GESTURES = "island_notification_gestures_v1"
    const val SKIP_SHOWN = "island_notif_skip_shown"
    const val KEEP_READING = "island_notif_keep_reading"

    const val DEFAULT_TOUCH_PAUSE = true
    const val DEFAULT_CONVERSATIONS = false
    const val DEFAULT_HUB_PANEL = false
    const val DEFAULT_SKIP_SHOWN = true
    const val DEFAULT_KEEP_READING = false

    const val SHOW = "show"
    const val OPEN = "open"
    const val ALL = "all"
    val bubbleModes = listOf(SHOW, OPEN, ALL)
    fun bubbleMode(raw: String?): String = raw?.takeIf { it in bubbleModes } ?: SHOW

    val durationMs = 2_000L..60_000L
    val durationSeconds = durationMs.first / 1000f..durationMs.last / 1000f
    fun validDurations(values: Map<String, Long>) = values.filterValues { it in durationMs }
}

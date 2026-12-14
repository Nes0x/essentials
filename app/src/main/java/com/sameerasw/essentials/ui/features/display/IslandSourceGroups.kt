package com.sameerasw.essentials.ui.features.display

import com.sameerasw.essentials.island.model.IslandPriorityEntries

internal enum class IslandSourceGroup {
    COMMUNICATION, DAILY, MEDIA, DEVICE, CONNECTION, EXTERNAL,
}

/** Presentation only: never use this order for runtime priority resolution. */
internal object IslandSourceGroups {
    fun group(id: String): IslandSourceGroup = when (id) {
        "calls", "notifications", "live_updates" -> IslandSourceGroup.COMMUNICATION
        "time", "timer", "alarm", "calendar", "navigation", "travel" -> IslandSourceGroup.DAILY
        "media" -> IslandSourceGroup.MEDIA
        "battery", "device_state", "flashlight", "sound_mode", "caffeinate", "conscious_gate" -> IslandSourceGroup.DEVICE
        "network", "hotspot", "devices", "starlink" -> IslandSourceGroup.CONNECTION
        else -> IslandSourceGroup.EXTERNAL
    }

    fun visible(order: List<String>, hidden: Set<String>): List<Pair<IslandSourceGroup, List<String>>> {
        val entries = (listOf("calls") + order.filter {
            it !in hidden && it != IslandPriorityEntries.HIDE_LINE
        }).distinct()
        return IslandSourceGroup.entries.mapNotNull { group ->
            entries.filter { this.group(it) == group }.takeIf { it.isNotEmpty() }?.let { group to it }
        }
    }

    fun priorityDraft(order: List<String>, hidden: Set<String>): List<String> =
        order.filter { it !in hidden } + IslandPriorityEntries.HIDE_LINE + order.filter { it in hidden }
}

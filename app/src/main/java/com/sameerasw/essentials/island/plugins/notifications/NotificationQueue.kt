package com.sameerasw.essentials.island.plugins.notifications

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert

/** Search once, wrapping around after the last entry. Hub snapshots are never live alerts. */
internal fun List<ActiveNotificationAlert>.nextUnseenIndex(start: Int, seen: Set<String>): Int? {
    for (offset in indices) {
        val index = (start + offset) % size
        val alert = this[index]
        if (!alert.hubOnly && alert.key !in seen) return index
    }
    return null
}

// Live arrivals can be appended behind an open card. Prefer evicting an
// archived entry over dropping a waiting message or replacing the open card.
internal fun List<ActiveNotificationAlert>.evictionIndex(current: Int, preserveNewest: Boolean): Int {
    val candidates = if (preserveNewest) indices else indices.reversed()
    val eligible = candidates.filter { it != current && (!preserveNewest || it != lastIndex) }
    return eligible.firstOrNull { this[it].hubOnly } ?: eligible.first()
}

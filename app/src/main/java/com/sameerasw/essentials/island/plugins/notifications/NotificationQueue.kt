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

/** Preserve icon positions while a card is open, but always use the latest alert objects. */
internal class NotificationStrip {
    private var positions = emptyMap<String, Int>()

    fun update(
        ranked: List<ActiveNotificationAlert>,
        open: Boolean,
        groupConversations: Boolean,
    ): List<ActiveNotificationAlert> {
        fun id(alert: ActiveNotificationAlert): String =
            if (groupConversations && alert.isConversation && !alert.ongoing && alert.conversationId != null) {
                "thread:" + alert.conversationId
            } else {
                "key:" + alert.key
            }

        val row = if (open && positions.isNotEmpty()) {
            ranked.sortedBy { positions[id(it)] ?: Int.MAX_VALUE }
        } else ranked
        positions = row.indices.associateBy { id(row[it]) }
        return row
    }

    fun clear() {
        positions = emptyMap()
    }
}

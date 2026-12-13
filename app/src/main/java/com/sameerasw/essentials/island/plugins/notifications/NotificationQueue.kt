package com.sameerasw.essentials.island.plugins.notifications

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.island.model.Presentation

/** Keep visibility separate from notification lifetime. Only visible changes require new icons. */
internal data class NotificationView(
    val visible: List<ActiveNotificationAlert>,
    val style: Presentation,
    val selected: ActiveNotificationAlert?,
) {
    companion object {
        fun project(
            queue: List<ActiveNotificationAlert>,
            current: Int,
            presentation: (String) -> Presentation,
        ): NotificationView {
            val visible = queue.filter { presentation(it.packageName) != Presentation.HIDDEN }
            val selected = queue.getOrNull(current)?.takeIf { it in visible } ?: visible.firstOrNull()
            return NotificationView(visible, selected?.let { presentation(it.packageName) } ?: Presentation.NORMAL, selected)
        }
    }
}

/** Search once, wrapping around after the last entry. Hub snapshots are never live alerts. */
internal fun List<ActiveNotificationAlert>.nextUnseenIndex(
    start: Int,
    seen: Set<String>,
    visible: (ActiveNotificationAlert) -> Boolean = { true },
): Int? {
    for (offset in indices) {
        val index = (start + offset) % size
        val alert = this[index]
        if (!alert.hubOnly && alert.key !in seen && visible(alert)) return index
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

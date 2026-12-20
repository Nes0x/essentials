package com.sameerasw.essentials.island.plugins.notifications

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.isSameConversation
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
            include: (ActiveNotificationAlert) -> Boolean = { true },
            presentation: (String) -> Presentation,
        ): NotificationView {
            val visible = mutableListOf<ActiveNotificationAlert>()
            var selected: ActiveNotificationAlert? = null
            var selectedPresentation = Presentation.NORMAL
            queue.forEachIndexed { index, alert ->
                val alertPresentation = presentation(alert.packageName)
                if (alertPresentation == Presentation.HIDDEN || !include(alert)) return@forEachIndexed

                visible.add(alert)
                if (selected == null || index == current) {
                    selected = alert
                    selectedPresentation = alertPresentation
                }
            }
            return NotificationView(visible, selectedPresentation, selected)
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
    var firstEligibleIndex: Int? = null
    for (index in candidates) {
        if (index == current || (preserveNewest && index == lastIndex)) continue
        if (this[index].hubOnly) return index
        if (firstEligibleIndex == null) firstEligibleIndex = index
    }
    return firstEligibleIndex ?: throw NoSuchElementException("List is empty.")
}

/** Keep the same group order for compact icons and expanded rows. */
internal class StableNotificationOrder {
    private var positions = emptyMap<String, Int>()

    fun <T> update(ranked: List<T>, open: Boolean, identity: (T) -> String): List<T> {
        val row = if (open && positions.isNotEmpty()) ranked.sortedBy { positions[identity(it)] ?: Int.MAX_VALUE } else ranked
        positions = row.indices.associateBy { identity(row[it]) }
        return row
    }

    fun clear() { positions = emptyMap() }
}

internal fun notificationDisplayRows(
    groups: List<List<ActiveNotificationAlert>>,
    visible: List<ActiveNotificationAlert>,
): List<ActiveNotificationAlert> {
    val ordered = groups.flatten()
    val keys = ordered.mapTo(hashSetOf()) { it.key }
    return ordered + visible.filter { it.key !in keys }
}

/** Preserve icon positions while a card is open, but always use the latest alert objects. */
internal class NotificationStrip {
    private val order = StableNotificationOrder()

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

        return order.update(ranked, open, ::id)
    }

    fun clear() = order.clear()
}

internal val ActiveNotificationAlert.panelClearable: Boolean
    get() = clearable && !ongoing

/** A gesture must never clear a hidden entry or a newer alert that reused its Android key. */
internal fun List<ActiveNotificationAlert>.panelClearKeys(current: List<ActiveNotificationAlert>): List<String> {
    val live = current.associateBy { it.key }
    return filter { it.panelClearable && live[it.key] === it }.map { it.key }
}

/** A single popup must not limit the separate hub's stored notifications. */
internal fun notificationQueueLimit(hub: Boolean, queue: Boolean, maxQueue: Int, maxHub: Int): Int =
    if (hub) maxHub else if (queue) maxQueue else 1

internal fun shouldCollapseHiddenNotification(
    current: ActiveNotificationAlert?,
    showing: Boolean,
    isVisible: (ActiveNotificationAlert) -> Boolean,
): Boolean = showing && current != null && !isVisible(current)

/** Preserve the seen state when a quiet conversation update replaces its Android key. */
internal fun MutableSet<String>.transferSeenKey(previous: String, next: String) {
    if (previous != next && remove(previous)) add(next)
}

/** Null is an unavailable snapshot, not an empty notification list. */
internal fun List<ActiveNotificationAlert>.missingAndroidKeys(active: Set<String>?): List<String> =
    if (active == null) emptyList() else filter { !it.key.startsWith("simulated_") && it.key !in active }.map { it.key }

/** Manual browsing follows the displayed row, independently of popup delivery. */
internal fun List<ActiveNotificationAlert>.nextDisplayedNotification(currentKey: String): ActiveNotificationAlert? {
    if (size < 2) return null
    val current = indexOfFirst { it.key == currentKey }
    return if (current < 0) firstOrNull() else this[(current + 1) % size]
}

// Separate from the visible popup queue and the hub, whose timers and snapshots
// must not expire or mark an owner-hidden arrival as delivered.
internal class DeferredNotificationQueue(private val limit: Int) {
    private val entries = LinkedHashMap<String, ActiveNotificationAlert>()

    fun find(alert: ActiveNotificationAlert, grouped: Boolean): ActiveNotificationAlert? =
        entries[alert.key] ?: if (grouped) entries.values.firstOrNull { it.isSameConversation(alert) } else null

    fun put(alert: ActiveNotificationAlert, grouped: Boolean, moveToEnd: Boolean = true) {
        val previous = find(alert, grouped)
        if (previous != null && !moveToEnd && previous.key != alert.key) {
            // Changing the Android key must not move a correction behind later arrivals.
            val ordered = entries.values.toList()
            entries.clear()
            for (item in ordered) {
                val value = if (item === previous) alert else item
                entries[value.key] = value
            }
            return
        }
        if (previous != null && moveToEnd) entries.remove(previous.key)
        entries[alert.key] = alert
        while (entries.size > limit) entries.remove(entries.keys.first())
    }

    fun updateEdit(alert: ActiveNotificationAlert, grouped: Boolean = false, update: (ActiveNotificationAlert) -> ActiveNotificationAlert) {
        val previous = find(alert, grouped) ?: return
        if (alert.isSameConversation(previous)) put(update(previous), grouped, moveToEnd = false)
    }

    fun ready(visible: (ActiveNotificationAlert) -> Boolean): List<ActiveNotificationAlert> =
        entries.values.filter(visible)

    fun contains(alert: ActiveNotificationAlert): Boolean = entries[alert.key] === alert

    fun take(alert: ActiveNotificationAlert): Boolean {
        if (!contains(alert)) return false
        entries.remove(alert.key)
        return true
    }

    fun removeMatching(alert: ActiveNotificationAlert, grouped: Boolean) {
        find(alert, grouped)?.let { entries.remove(it.key) }
    }

    fun discardUnless(keep: (ActiveNotificationAlert) -> Boolean) {
        entries.entries.removeAll { !keep(it.value) }
    }

    fun remove(key: String) { entries.remove(key) }
    fun clear() { entries.clear() }
}

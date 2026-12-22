package com.sameerasw.essentials.island.plugins.notifications

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.isSameConversation
import com.sameerasw.essentials.domain.model.isConversationEditOf
import com.sameerasw.essentials.domain.model.isOlderPostThan
import com.sameerasw.essentials.island.model.NotificationGrouping
import com.sameerasw.essentials.island.model.Presentation

/** Only the explicitly opened key may keep its screen mode across transient bar changes. */
internal class NotificationReading(
    val key: String,
    private val presentation: (ActiveNotificationAlert) -> Presentation,
) {
    fun resolve(alert: ActiveNotificationAlert, automatic: (ActiveNotificationAlert) -> Presentation) =
        if (key == alert.key) presentation(alert) else automatic(alert)
}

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
            presentation: (ActiveNotificationAlert) -> Presentation,
        ): NotificationView {
            val visible = mutableListOf<ActiveNotificationAlert>()
            var selected: ActiveNotificationAlert? = null
            var selectedPresentation = Presentation.NORMAL
            queue.forEachIndexed { index, alert ->
                val alertPresentation = presentation(alert)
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

/** Separating display rows must not disable the user's global conversation history. */
internal fun NotificationGrouping.keepsConversationHistory(enabledByDefault: Boolean): Boolean =
    this == NotificationGrouping.GROUP || enabledByDefault

/** An exception applies to both sides of a merge, regardless of which alert arrived first. */
internal class ConversationGrouping(
    private val partition: (ActiveNotificationAlert) -> Boolean = { true },
    private val enabled: (ActiveNotificationAlert) -> Boolean,
) {
    fun combines(first: ActiveNotificationAlert, second: ActiveNotificationAlert): Boolean =
        first.isSameConversation(second) && enabled(first) && enabled(second) && partition(first) == partition(second)

    fun sameEntry(first: ActiveNotificationAlert, second: ActiveNotificationAlert): Boolean =
        first.key == second.key || combines(first, second)

    fun threadIdentity(alert: ActiveNotificationAlert): String? =
        alert.conversationId?.takeIf { alert.isConversation && !alert.ongoing && enabled(alert) }
            ?.let { "thread:${alert.packageName}:${partition(alert)}:$it" }

    companion object {
        val None = ConversationGrouping { false }
        val All = ConversationGrouping { true }
    }
}

/**
 * A native active notification key represents an independently actionable row.
 * Conversation IDs are history hints, never a license to discard another active key.
 */
internal class HubSnapshot(
    incoming: List<ActiveNotificationAlert>,
    stored: List<ActiveNotificationAlert>,
    grouping: ConversationGrouping,
) {
    val live = incoming.distinctBy { it.key }
    private val liveKeys = live.mapTo(hashSetOf()) { it.key }
    private val storedKeys = stored.mapTo(hashSetOf()) { it.key }
    private val missing = stored.filter { it.key !in liveKeys && !it.key.startsWith("simulated_") }
    private val threadCounts = live.mapNotNull(grouping::threadIdentity).groupingBy { it }.eachCount()
    private val missingByThread = missing.mapNotNull { alert ->
        grouping.threadIdentity(alert)?.let { it to alert }
    }.groupBy({ it.first }, { it.second })

    // Only migrate an edited conversation when its old key is no longer active and
    // there is exactly one unambiguous successor. Simultaneous keys stay separate.
    private val replacements = live.mapNotNull { alert ->
        if (alert.key in storedKeys) return@mapNotNull null
        val thread = grouping.threadIdentity(alert) ?: return@mapNotNull null
        if (threadCounts[thread] != 1) return@mapNotNull null
        val former = missingByThread[thread]?.singleOrNull() ?: return@mapNotNull null
        if (!alert.isConversationEditOf(former) || alert.isOlderPostThan(former)) return@mapNotNull null
        alert.key to former.key
    }.toMap()
    private val replacedKeys = replacements.values.toHashSet()
    val staleKeys = missing.map { it.key }.filter { it !in replacedKeys }

    fun storedKey(alert: ActiveNotificationAlert): String = replacements[alert.key] ?: alert.key
}

internal fun List<ActiveNotificationAlert>.existingAlertIndex(
    incoming: ActiveNotificationAlert,
    grouping: ConversationGrouping,
    keepNativeKeys: Boolean,
): Int = indexOfFirst { it.key == incoming.key }.takeIf { it >= 0 }
    ?: if (keepNativeKeys) -1 else indexOfFirst { grouping.combines(incoming, it) }

/** Preserve icon positions while a card is open, but always use the latest alert objects. */
internal class NotificationStrip(private val grouping: ConversationGrouping) {
    private val order = StableNotificationOrder()

    fun update(ranked: List<ActiveNotificationAlert>, open: Boolean): List<ActiveNotificationAlert> =
        order.update(ranked, open) { grouping.threadIdentity(it) ?: "key:${it.key}" }

    fun clear() = order.clear()
}

internal fun ActiveNotificationAlert.shadeBucket(grouping: NotificationGrouping) =
    if (grouping == NotificationGrouping.SEPARATE) "key:$key" else "app:$packageName"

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

/** Android edits can keep the original display timestamp and notification key. */
internal fun ActiveNotificationAlert.samePanelVersion(other: ActiveNotificationAlert?) =
    other != null && key == other.key && packageName == other.packageName &&
        sourcePostTime == other.sourcePostTime && timestamp == other.timestamp &&
        title == other.title && text == other.text && expandedText == other.expandedText &&
        panelClearable && other.panelClearable

internal fun shouldCollapseHiddenNotification(showing: Boolean, hidden: Boolean) = showing && hidden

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
internal class DeferredNotificationQueue(
    private val limit: Int,
    private val grouping: ConversationGrouping,
    private val keepNativeKeys: () -> Boolean = { false },
) {
    private val entries = LinkedHashMap<String, ActiveNotificationAlert>()

    fun find(alert: ActiveNotificationAlert): ActiveNotificationAlert? =
        entries[alert.key] ?: if (keepNativeKeys()) null else entries.values.firstOrNull { grouping.combines(alert, it) }

    fun put(alert: ActiveNotificationAlert, moveToEnd: Boolean = true) {
        val previous = find(alert)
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

    fun updateEdit(alert: ActiveNotificationAlert, update: (ActiveNotificationAlert) -> ActiveNotificationAlert) {
        val previous = find(alert) ?: return
        if (alert.isSameConversation(previous)) put(update(previous), moveToEnd = false)
    }

    fun ready(visible: (ActiveNotificationAlert) -> Boolean): List<ActiveNotificationAlert> =
        entries.values.filter(visible)

    fun contains(alert: ActiveNotificationAlert): Boolean = entries[alert.key] === alert

    fun take(alert: ActiveNotificationAlert): Boolean {
        if (!contains(alert)) return false
        entries.remove(alert.key)
        return true
    }

    fun removeMatching(alert: ActiveNotificationAlert) {
        find(alert)?.let { entries.remove(it.key) }
    }

    fun discardUnless(keep: (ActiveNotificationAlert) -> Boolean) {
        entries.entries.removeAll { !keep(it.value) }
    }

    fun remove(key: String) { entries.remove(key) }
    fun clear() { entries.clear() }
}

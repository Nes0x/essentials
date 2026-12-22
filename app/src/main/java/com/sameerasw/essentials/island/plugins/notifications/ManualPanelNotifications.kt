package com.sameerasw.essentials.island.plugins.notifications

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert

/**
 * Manual panels browse Android's active notifications, not the bounded, expiring popup queue.
 * Each native key remains actionable even if the app shares a conversation shortcut.
 */
internal class ManualPanelNotifications {
    private var active: List<ActiveNotificationAlert>? = null

    fun rows(queue: List<ActiveNotificationAlert>): List<ActiveNotificationAlert> =
        active?.let { it + queue.filter { alert -> alert.key.startsWith("simulated_") } } ?: queue

    fun replace(
        snapshot: List<ActiveNotificationAlert>?,
        queue: List<ActiveNotificationAlert>,
        grouping: ConversationGrouping,
    ) {
        if (snapshot == null) return // An unavailable listener is not an empty notification list.
        val knownByKey = (active.orEmpty() + queue).groupBy { it.key }
        active = snapshot.distinctBy { it.key }.map { native ->
            val previous = knownByKey[native.key].orEmpty().filter {
                grouping.combines(native, it) && it.sourcePostTime == native.sourcePostTime &&
                    it.text == native.text && it.latestMessageTimestamp == native.latestMessageTimestamp
            }.maxByOrNull { it.conversationMessages.size }
            // Keep accumulated history for an unchanged conversation, but use Android's
            // latest actions, ranking, clearability and privacy for every panel row.
            if (previous != null && previous.conversationMessages.size > native.conversationMessages.size) {
                native.copy(conversationMessages = previous.conversationMessages)
            } else native
        }
    }

    fun remove(key: String) {
        active = active?.filterNot { it.key == key }
    }

    fun clear() { active = null }
}

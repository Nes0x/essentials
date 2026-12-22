package com.sameerasw.essentials.island.plugins.notifications

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.hasNewPopupContentAfter
import com.sameerasw.essentials.domain.model.isConversationEditOf
import com.sameerasw.essentials.domain.model.isOlderPostThan
import com.sameerasw.essentials.island.model.NotificationGrouping
import com.sameerasw.essentials.island.model.NotificationLayout

/** A display group never merges the underlying alerts or changes the popup queue. */
internal data class NotificationSlot(val members: List<ActiveNotificationAlert>) {
    val lead get() = members.first()
    val grouped get() = members.size > 1
    val key get() = if (grouped) "group:${lead.packageName}" else lead.key

    fun nextKey(selected: String?): String {
        val index = members.indexOfFirst { it.key == selected }
        return members[(index + 1) % members.size].key
    }
}

internal fun notificationSlots(
    rows: List<ActiveNotificationAlert>,
    grouping: (ActiveNotificationAlert) -> NotificationGrouping,
    layout: (ActiveNotificationAlert) -> NotificationLayout,
): List<NotificationSlot> {
    val buckets = linkedMapOf<String, MutableList<ActiveNotificationAlert>>()
    val requireGroup = mutableSetOf<String>()
    for (row in rows) {
        val mode = layout(row)
        val grouped = (mode == NotificationLayout.GROUPED || mode == NotificationLayout.GROUPS_ONLY) &&
            !row.ongoing && grouping(row) != NotificationGrouping.SEPARATE
        val key = if (grouped) "app:${row.packageName}" else "key:${row.key}"
        if (mode == NotificationLayout.GROUPS_ONLY) requireGroup.add(key)
        buckets.getOrPut(key) { mutableListOf() }.add(row)
    }
    return buckets.mapNotNull { (key, members) ->
        if (members.size == 1 && key in requireGroup) null else NotificationSlot(members)
    }
}

internal data class QuickPanelRow(val slot: NotificationSlot, val silentHeading: Boolean = false)

/** Keep existing groups and clear targets intact; only the Quick panel presentation is sectioned. */
internal fun quickPanelRows(
    slots: List<NotificationSlot>,
    expanded: (String) -> Boolean,
): List<QuickPanelRow> = buildList {
    val (quiet, standard) = slots.partition { slot -> slot.members.all { it.isSilent } }
    fun append(slot: NotificationSlot, heading: Boolean = false) {
        add(QuickPanelRow(slot, heading))
        if (!slot.grouped || !expanded(slot.key)) return
        val (silentMembers, otherMembers) = slot.members.partition { it.isSilent }
        otherMembers.forEach { add(QuickPanelRow(NotificationSlot(listOf(it)))) }
        silentMembers.forEachIndexed { index, member ->
            add(QuickPanelRow(NotificationSlot(listOf(member)), silentHeading = index == 0 && otherMembers.isNotEmpty()))
        }
    }
    standard.forEach { append(it) }
    quiet.forEachIndexed { index, slot -> append(slot, heading = index == 0) }
}

internal fun ActiveNotificationAlert.isNewArrival(previous: ActiveNotificationAlert?) =
    !editOnly && (previous == null || !isOlderPostThan(previous) &&
        !isConversationEditOf(previous) && hasNewPopupContentAfter(previous))

internal const val PULSE_WINDOW_MS = 650L

/** Absolute arrival times prevent a later recomposition or scroll from replaying old alerts. */
@Composable
internal fun ArrivalIndicator(arrival: Long?, content: @Composable () -> Unit) {
    if (arrival == null) {
        content()
        return
    }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(arrival) {
        scale.snapTo(1f)
        if (SystemClock.uptimeMillis() - arrival < PULSE_WINDOW_MS) {
            scale.animateTo(0.65f, tween(125))
            scale.animateTo(1f, tween(235))
        }
    }
    Box(Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        alpha = scale.value
    }) { content() }
}

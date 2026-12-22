package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.ConversationMessage
import com.sameerasw.essentials.island.model.NotificationGrouping
import com.sameerasw.essentials.island.model.NotificationLayout
import com.sameerasw.essentials.island.plugins.notifications.ConversationGrouping
import com.sameerasw.essentials.island.plugins.notifications.HubSnapshot
import com.sameerasw.essentials.island.plugins.notifications.DeferredNotificationQueue
import com.sameerasw.essentials.island.plugins.notifications.existingAlertIndex
import com.sameerasw.essentials.island.plugins.notifications.notificationSlots
import org.junit.Assert.*
import org.junit.Test

class HubSnapshotTest {
    private val reports = List(4) { index ->
        ActiveNotificationAlert(
            "report-$index", "com.google.android.googlequicksearchbox", "Report $index",
            "Details $index", null, null, timestamp = 100L + index,
            isConversation = true, conversationId = "shared-shortcut", hubOnly = true,
        )
    }

    @Test fun allActiveKeysReachTheCarouselEvenWithOneConversationShortcut() {
        val stored = listOf(reports.last())
        val snapshot = HubSnapshot(reports, stored, ConversationGrouping.All)
        assertEquals(reports, snapshot.live)
        assertTrue(snapshot.staleKeys.isEmpty())
        assertEquals(reports.map { it.key }, snapshot.live.map(snapshot::storedKey))
        val individual = notificationSlots(snapshot.live, { NotificationGrouping.SEPARATE }) { NotificationLayout.INDIVIDUAL }
        assertEquals(4, individual.size)
        val grouped = notificationSlots(snapshot.live, { NotificationGrouping.DEFAULT }) { NotificationLayout.GROUPED }
        assertEquals(reports, grouped.single().members)
    }

    @Test fun liveHubArrivalCannotReplaceAnotherActiveKey() {
        val stored = listOf(reports.first())
        assertEquals(-1, stored.existingAlertIndex(reports.last(), ConversationGrouping.All, keepNativeKeys = true))
        assertEquals(0, stored.existingAlertIndex(reports.first().copy(text = "Edited"), ConversationGrouping.All, keepNativeKeys = true))
        assertEquals(0, stored.existingAlertIndex(reports.last(), ConversationGrouping.All, keepNativeKeys = false))
    }

    @Test fun deferredHubPreviewsAlsoPreserveTheirNativeKeys() {
        val deferred = DeferredNotificationQueue(20, ConversationGrouping.All) { true }
        reports.forEach { deferred.put(it) }
        assertEquals(reports, deferred.ready { true })
        deferred.removeMatching(reports.first())
        assertEquals(reports.drop(1), deferred.ready { true })
    }

    @Test fun snapshotPrunesOnlyMissingNativeKeysAndDeduplicatesIdenticalKeys() {
        val simulation = reports.first().copy(key = "simulated_demo")
        val snapshot = HubSnapshot(listOf(reports[1], reports[1], reports[3]), reports + simulation, ConversationGrouping.All)
        assertEquals(listOf(reports[1], reports[3]), snapshot.live)
        assertEquals(listOf(reports[0].key, reports[2].key), snapshot.staleKeys)
    }

    @Test fun actualConversationEditCanMoveAfterAndroidRetiresTheOldKey() {
        val old = reports.first().copy(text = "Hello", conversationMessages = listOf(ConversationMessage("Hello", 10L)))
        val edit = old.copy(key = "replacement", text = "Hello!", conversationMessages = listOf(ConversationMessage("Hello!", 10L)))
        val replaced = HubSnapshot(listOf(edit), listOf(old), ConversationGrouping.All)
        assertEquals(old.key, replaced.storedKey(edit))
        assertTrue(replaced.staleKeys.isEmpty())
        val simultaneous = HubSnapshot(listOf(old, edit), listOf(old), ConversationGrouping.All)
        assertEquals(edit.key, simultaneous.storedKey(edit))
        assertTrue(simultaneous.staleKeys.isEmpty())
    }
}

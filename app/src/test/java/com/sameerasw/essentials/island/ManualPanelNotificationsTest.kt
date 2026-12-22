package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.ConversationMessage
import com.sameerasw.essentials.island.model.NotificationGrouping
import com.sameerasw.essentials.island.model.NotificationLayout
import com.sameerasw.essentials.island.plugins.notifications.ConversationGrouping
import com.sameerasw.essentials.island.plugins.notifications.ManualPanelNotifications
import com.sameerasw.essentials.island.plugins.notifications.notificationSlots
import com.sameerasw.essentials.island.plugins.notifications.panelClearKeys
import com.sameerasw.essentials.island.plugins.notifications.quickPanelRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualPanelNotificationsTest {
    private val reports = List(4) { index ->
        ActiveNotificationAlert(
            key = "report-$index",
            packageName = "com.google.android.googlequicksearchbox",
            title = "Report $index",
            text = "Independent scheduled report $index",
            icon = null,
            contentIntent = null,
            sourcePostTime = 100L + index,
            timestamp = 100L + index,
            // Even a shared messaging shortcut must not discard an active Android key.
            isConversation = true,
            conversationId = "shared-shortcut",
            hubOnly = true,
        )
    }

    @Test fun panelRecoversAllFourActiveReportsWithOnlyOneInPopupQueue() {
        val panel = ManualPanelNotifications()
        val queue = mutableListOf(reports.last().copy(hubOnly = false))
        panel.replace(reports, queue, ConversationGrouping.All)
        val rows = panel.rows(queue)
        assertEquals(reports.map { it.key }, rows.map { it.key })
        assertEquals(1, queue.size)
        assertFalse(queue.single().hubOnly)
        val separate = notificationSlots(rows, { NotificationGrouping.SEPARATE }) { NotificationLayout.GROUPED }
        assertEquals(4, separate.size)
        val grouped = notificationSlots(rows, { NotificationGrouping.DEFAULT }) { NotificationLayout.GROUPED }
        assertEquals(4, grouped.single().members.size)
        assertEquals(reports.map { it.key }, quickPanelRows(grouped) { true }.drop(1).map { it.slot.lead.key })
        assertEquals(reports.map { it.key }, rows.panelClearKeys(rows))
    }

    @Test fun queueExpirationAndLimitsDoNotAffectManualList() {
        val panel = ManualPanelNotifications()
        val queue = mutableListOf(reports.last())
        panel.replace(reports, queue, ConversationGrouping.None)
        queue.clear()
        assertEquals(reports, panel.rows(queue))
        panel.clear()
        assertTrue(panel.rows(queue).isEmpty())
    }

    @Test fun removalReplacementAndUnavailableSnapshotsRespectNativeKeys() {
        val panel = ManualPanelNotifications()
        val queue = listOf(reports.first())
        panel.replace(reports, queue, ConversationGrouping.All)
        panel.remove(reports.first().key)
        assertEquals(reports.drop(1), panel.rows(queue))
        panel.replace(null, queue, ConversationGrouping.All)
        assertEquals(reports.drop(1), panel.rows(queue))
        val replacement = reports.last().copy(text = "Edited", clearable = false)
        panel.replace(listOf(replacement), queue, ConversationGrouping.All)
        assertSame(replacement, panel.rows(queue).single())
        assertTrue(listOf(reports.last()).panelClearKeys(panel.rows(queue)).isEmpty())
        panel.replace(emptyList(), queue, ConversationGrouping.All)
        assertTrue(panel.rows(queue).isEmpty())
    }

    @Test fun unchangedConversationRetainsHistoryButUsesLatestNativeActionsAndPrivacy() {
        val panel = ManualPanelNotifications()
        val native = reports.last().copy(conversationMessages = listOf(ConversationMessage("latest", 2L)))
        val queued = native.copy(conversationMessages = listOf(ConversationMessage("older", 1L), ConversationMessage("latest", 2L)), clearable = true)
        val protected = native.copy(clearable = false, privateOnLockScreen = true)
        panel.replace(listOf(protected), listOf(queued), ConversationGrouping.All)
        assertEquals(queued.conversationMessages, panel.rows(emptyList()).single().conversationMessages)
        assertFalse(panel.rows(emptyList()).single().clearable)
        assertTrue(panel.rows(emptyList()).single().privateOnLockScreen)
        panel.replace(listOf(protected), emptyList(), ConversationGrouping.All)
        assertEquals(queued.conversationMessages, panel.rows(emptyList()).single().conversationMessages)
        val newPost = protected.copy(text = "Different", sourcePostTime = 999L)
        panel.replace(listOf(newPost), emptyList(), ConversationGrouping.All)
        assertSame(newPost, panel.rows(emptyList()).single())
    }
}

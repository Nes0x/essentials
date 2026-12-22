package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.quietReplacement
import com.sameerasw.essentials.domain.model.isNewConversationMessageAfter
import com.sameerasw.essentials.domain.model.hasNewPopupContentAfter
import com.sameerasw.essentials.domain.model.ConversationMessage
import com.sameerasw.essentials.domain.model.conversationShortcutIdentity
import com.sameerasw.essentials.domain.model.isSameConversation
import com.sameerasw.essentials.domain.model.shouldReopenAfter
import com.sameerasw.essentials.domain.model.withConversationHistory
import com.sameerasw.essentials.domain.model.readableNotificationText
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.QueueOverflow
import com.sameerasw.essentials.island.ui.queueVisible
import com.sameerasw.essentials.island.plugins.notifications.panelClearKeys
import com.sameerasw.essentials.island.plugins.notifications.shadeBucket
import com.sameerasw.essentials.island.plugins.notifications.samePanelVersion
import com.sameerasw.essentials.island.plugins.notifications.NotificationReading
import com.sameerasw.essentials.island.model.capturePanelVisibility
import com.sameerasw.essentials.island.model.NotificationGrouping
import com.sameerasw.essentials.island.plugins.notifications.togglePanelExpandedKey
import com.sameerasw.essentials.island.plugins.notifications.ConversationGrouping
import com.sameerasw.essentials.island.plugins.notifications.keepsConversationHistory
import com.sameerasw.essentials.island.plugins.notifications.DeferredNotificationQueue
import com.sameerasw.essentials.island.plugins.notifications.NotificationView
import com.sameerasw.essentials.island.plugins.notifications.NotificationStrip
import com.sameerasw.essentials.island.plugins.notifications.StableNotificationOrder
import com.sameerasw.essentials.island.plugins.notifications.notificationDisplayRows
import com.sameerasw.essentials.island.plugins.notifications.nextDisplayedNotification
import com.sameerasw.essentials.island.plugins.notifications.nextUnseenIndex
import com.sameerasw.essentials.island.plugins.notifications.evictionIndex
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.sameerasw.essentials.utils.notification.NotificationRepostFilter
import com.sameerasw.essentials.services.BubbleDisposition
import com.sameerasw.essentials.services.bubblePolicy
import com.sameerasw.essentials.services.NotificationDeliveryGate
import com.sameerasw.essentials.domain.model.matchesCopiedOtp
import com.sameerasw.essentials.island.plugins.notifications.notificationQueueLimit
import com.sameerasw.essentials.island.plugins.notifications.transferSeenKey
import com.sameerasw.essentials.island.plugins.notifications.missingAndroidKeys
import com.sameerasw.essentials.island.plugins.notifications.shouldCollapseHiddenNotification

class ConversationNotificationTest {
    private val first = ActiveNotificationAlert(
        key = "chat",
        packageName = "com.facebook.orca",
        title = "Alice",
        text = "Hi",
        icon = null,
        contentIntent = null,
        isConversation = true,
    )

    @Test fun separateRowsStillReadSuccessiveMessagesFromOneMessengerThread() {
        val rule = NotificationGrouping.SEPARATE
        val grouping = ConversationGrouping { rule.keepsConversationHistory(enabledByDefault = true) }
        val earlier = first.copy(conversationId = "alice", conversationMessages = listOf(ConversationMessage("Hi", 10L)))
        val next = earlier.copy(key = "replacement", text = "Are you there?",
            conversationMessages = listOf(ConversationMessage("Are you there?", 20L)))
        val otherThread = next.copy(key = "other", conversationId = "bob")
        assertTrue(grouping.combines(earlier, next))
        assertFalse(grouping.combines(earlier, otherThread))
        assertFalse(grouping.combines(earlier, next.copy(packageName = "another.app")))
        assertTrue(earlier.shadeBucket(rule) != otherThread.shadeBucket(rule))
        val merged = next.withConversationHistory(earlier, append = true)
        assertEquals("Hi\nAre you there?", merged.readableNotificationText(next.text, rule.keepsConversationHistory(true)))
        assertFalse(rule.keepsConversationHistory(enabledByDefault = false))
        assertTrue(NotificationGrouping.GROUP.keepsConversationHistory(enabledByDefault = false))
    }

    @Test fun readingKeepsOnlyTheOpenedKeyAndRechecksReplacementsWhenTheBarHides() {
        var fullscreen = false
        val style = { alert: ActiveNotificationAlert, full: Boolean ->
            if (full || alert.text == "private") Presentation.HIDDEN else Presentation.NORMAL
        }
        val reading = NotificationReading(first.key, capturePanelVisibility(fullscreen, style))
        fullscreen = true
        val automatic = { alert: ActiveNotificationAlert -> style(alert, fullscreen) }
        assertEquals(Presentation.HIDDEN, automatic(first))
        assertEquals(Presentation.NORMAL, reading.resolve(first.copy(text = "edited"), automatic))
        assertEquals(Presentation.HIDDEN, reading.resolve(first.copy(text = "private"), automatic))
        assertEquals(Presentation.HIDDEN, reading.resolve(first.copy(key = "other"), automatic))
    }

    @Test fun undoWindowDoesNotDismissAnEditWithTheSameKeyAndTimestamp() {
        assertTrue(first.samePanelVersion(first.copy()))
        assertFalse(first.samePanelVersion(first.copy(text = "Edited")))
        assertFalse(first.samePanelVersion(first.copy(sourcePostTime = 123)))
        assertFalse(first.samePanelVersion(first.copy(clearable = false)))
        assertFalse(first.samePanelVersion(null))
    }

    @Test fun separateRowsFromTheSameAppStayOutOfTheShadeGroup() {
        val other = first.copy(key = "other")
        val grouped = first.shadeBucket(NotificationGrouping.GROUP)
        assertEquals(grouped, other.shadeBucket(NotificationGrouping.DEFAULT))
        assertTrue(grouped != other.shadeBucket(NotificationGrouping.SEPARATE))
        assertTrue(first.shadeBucket(NotificationGrouping.SEPARATE) != other.shadeBucket(NotificationGrouping.SEPARATE))
    }

    @Test fun matchingMessageCanBeHiddenWithoutReplacingAVisibleMessageFromTheSameApp() {
        val shown = first.copy(conversationId = "thread", key = "shown", text = "Hello")
        val hidden = shown.copy(key = "hidden", text = "private")
        val render = NotificationView.project(listOf(hidden, shown), 0) {
            if (it.text == "private") Presentation.HIDDEN else Presentation.LINE
        }
        assertEquals(NotificationView(listOf(shown), Presentation.LINE, shown), render)
        val grouping = ConversationGrouping(partition = { it.text != "private" }) { true }
        assertFalse(grouping.combines(shown, hidden))
        assertTrue(grouping.combines(shown, shown.copy(key = "replacement")))
        val deferred = DeferredNotificationQueue(4, grouping)
        deferred.put(shown)
        deferred.put(hidden)
        assertEquals(listOf(shown, hidden), deferred.ready { true })
    }

    @Test fun repeatedCorrectionsAcrossKeysKeepTheThreadAndItsOriginalRank() {
        val anchor = ConversationMessage("Question", 10L, "Bob")
        val answer = ConversationMessage("Answer", 20L, "Alice")
        val later = ConversationMessage("Thanks", 30L, "Bob")
        var stored = first.copy(conversationId = "thread", timestamp = 30L, sourcePostTime = 30L,
            latestMessageTimestamp = 30L, conversationMessages = listOf(anchor, answer, later))
        for (time in 31L..36L) {
            val revised = answer.copy(text = "Revision $time", timestamp = time)
            val update = stored.copy(key = "key-$time", timestamp = time, sourcePostTime = time,
                latestMessageTimestamp = time, conversationMessages = listOf(revised, later))
            assertFalse(update.shouldReopenAfter(stored, wasShown = true, allowRepeat = true))
            stored = update.quietReplacement(stored, grouped = true)
            assertEquals(listOf(anchor, revised, later), stored.conversationMessages)
            assertEquals(30L, stored.timestamp)
            assertEquals(time, stored.sourcePostTime)
            assertEquals(stored, update.quietReplacement(stored, grouped = true))
        }
    }

    @Test fun correctionAndReplyInOneDeliveryAppendOnlyTheReply() {
        val anchor = ConversationMessage("Question", 10L, "Bob")
        val old = ConversationMessage("Typo", 20L, "Alice")
        val prefix = ConversationMessage("Earlier", 1L, "Alice")
        val before = first.copy(latestMessageTimestamp = 20L, conversationMessages = listOf(prefix, anchor, old))
        val messages = listOf(anchor, old.copy(text = "Fixed", timestamp = 30L), ConversationMessage("OK", 40L, "Bob"))
        val update = before.copy(latestMessageTimestamp = 40L, conversationMessages = messages)
        assertTrue(update.isNewConversationMessageAfter(before))
        val merged = update.withConversationHistory(before, append = true)
        assertEquals(listOf(prefix) + messages, merged.conversationMessages)
        assertEquals(merged, update.withConversationHistory(merged, append = true))
    }

    @Test fun singleMessageCorrectionAcrossKeysUsesSenderAndTimeWithinOneThread() {
        val a = ConversationMessage("Alice", 10L, "a")
        val b = ConversationMessage("Bob", 10L, "b")
        val before = first.copy(conversationId = "one", hubOnly = true, conversationMessages = listOf(a, b))
        val revised = a.copy(text = "Edited")
        val update = first.copy(key = "new", conversationId = "one", conversationMessages = listOf(revised))
        assertFalse(update.shouldReopenAfter(before, wasShown = true, allowRepeat = true))
        assertEquals(listOf(revised, b), update.quietReplacement(before, true).conversationMessages)
        assertFalse(update.copy(conversationId = "two").isSameConversation(before))
    }

    @Test fun groupedEditInvalidatesPendingSnapshotWithoutReorderingOrLosingOtherThreads() {
        val deferred = DeferredNotificationQueue(4, ConversationGrouping.All)
        val old = first.copy(conversationId = "one", sourcePostTime = 10L)
        val other = old.copy(key = "other", conversationId = "two")
        deferred.put(old)
        deferred.put(other)
        val snapshot = deferred.ready { true }.first()
        val edit = old.copy(key = "replacement", text = "Fixed", editOnly = true, sourcePostTime = 20L)
        deferred.updateEdit(edit) { edit.quietReplacement(it, true) }
        assertFalse(deferred.take(snapshot))
        deferred.remove(old.key)
        val updated = deferred.ready { true }.first()
        assertEquals("Fixed", updated.text)
        assertEquals(listOf(updated, other), deferred.ready { true })
        assertTrue(deferred.take(updated))
        assertTrue(deferred.take(other))
    }

    @Test fun olderExtractionFinishingAfterAnEditCannotRestoreStaleText() {
        val gate = NotificationDeliveryGate()
        val old = first.copy(sourcePostTime = 10L)
        val slow = gate.begin(old.key)
        val fast = gate.begin(old.key)
        val edit = old.copy(text = "Fixed", sourcePostTime = 20L, editOnly = true)
        assertTrue(gate.finish(old.key, fast))
        val stored = edit.quietReplacement(old, grouped = true)
        assertTrue(gate.finish(old.key, slow))
        for (grouped in listOf(false, true)) {
            assertEquals(stored, old.quietReplacement(stored, grouped))
            assertFalse(old.shouldReopenAfter(stored, wasShown = false, allowRepeat = true))
        }
    }

    @Test fun identicalUntimedMessagesFromDifferentSendersAreNotAnOverlap() {
        val a = ConversationMessage("Yes", senderId = "Alice")
        val b = a.copy(senderId = "Bob")
        val old = first.copy(conversationMessages = listOf(a))
        val next = first.copy(conversationMessages = listOf(b))
        assertEquals(listOf(a, b), next.withConversationHistory(old, true).conversationMessages)
    }

    @Test fun deferredNotificationsWaitForVisibilityAndAreConsumedOnlyOnce() {
        val deferred = DeferredNotificationQueue(20, ConversationGrouping.None)
        deferred.put(first)
        assertTrue(deferred.ready { false }.isEmpty())
        assertEquals(listOf(first), deferred.ready { true })
        assertTrue(deferred.take(first))
        assertFalse(deferred.take(first))
    }

    @Test fun deferredRemovalAndReplacementInvalidateStaleSnapshots() {
        val deferred = DeferredNotificationQueue(20, ConversationGrouping.None)
        deferred.put(first)
        val edited = first.copy(text = "Edited")
        deferred.updateEdit(edited) { edited }
        assertFalse(deferred.take(first))
        assertEquals(listOf(edited), deferred.ready { true })
        deferred.remove(edited.key)
        assertFalse(deferred.take(edited))
    }

    @Test fun newDeferredMessageMovesToNewestButEditsKeepTheirPosition() {
        val deferred = DeferredNotificationQueue(20, ConversationGrouping.None)
        val other = first.copy(key = "other", isConversation = false)
        val next = first.copy(text = "New message")
        deferred.put(first)
        deferred.put(other)
        deferred.put(next)
        assertEquals(listOf(other, next), deferred.ready { true })
        val edited = other.copy(text = "Edit")
        deferred.put(edited, moveToEnd = false)
        assertEquals(listOf(edited, next), deferred.ready { true })
    }

    @Test fun deferredQueueIsBoundedAndCoalescesGroupedConversations() {
        val deferred = DeferredNotificationQueue(2, ConversationGrouping.All)
        val firstThread = first.copy(conversationId = "thread")
        val replacement = firstThread.copy(key = "new", text = "Reply")
        deferred.put(firstThread)
        deferred.put(replacement)
        assertEquals(listOf(replacement), deferred.ready { true })
        deferred.put(first.copy(key = "other", conversationId = "other"))
        deferred.put(first.copy(key = "latest", conversationId = "latest"))
        assertEquals(listOf("other", "latest"), deferred.ready { true }.map { it.key })
    }

    @Test fun keepSeparateDoesNotReplaceAGroupedAlertInEitherArrivalOrder() {
        val grouping = ConversationGrouping { !it.text.startsWith("Separate") }
        val original = first.copy(conversationId = "thread")
        val separate = original.copy(key = "separate", text = "Separate this")
        val replacement = original.copy(key = "replacement", text = "Reply")
        for (arrivals in listOf(listOf(original, separate), listOf(separate, original))) {
            val queue = DeferredNotificationQueue(4, grouping)
            arrivals.forEach { queue.put(it) }
            assertEquals(arrivals, queue.ready { true })
            queue.put(replacement)
            assertEquals(listOf(separate, replacement), queue.ready { true })
            queue.removeMatching(replacement)
            assertEquals(listOf(separate), queue.ready { true })
        }
    }

    @Test fun keepSeparateStillUpdatesTheSameAndroidKeyWithoutChangingItsSlot() {
        val grouping = ConversationGrouping.None
        val queue = DeferredNotificationQueue(4, grouping)
        val old = first.copy(conversationId = "thread")
        val other = old.copy(key = "other")
        val edit = old.copy(text = "Edited")
        queue.put(old)
        queue.put(other)
        queue.updateEdit(edit) { edit }
        assertEquals(listOf(edit, other), queue.ready { true })
        assertTrue(grouping.sameEntry(old, edit))
        assertFalse(grouping.sameEntry(old, other))
        assertEquals(null, grouping.threadIdentity(edit))
    }

    @Test fun distinctReportsSharingAnAppShortcutAreNotOneConversation() {
        val packageName = "com.google.android.googlequicksearchbox"
        val reports = (1..4).map { number ->
            first.copy(
                key = "report-$number",
                packageName = packageName,
                title = "Report $number",
                text = "Summary $number",
                // A plain alert may still be marked CATEGORY_MESSAGE by Android.
                isConversation = true,
                conversationId = conversationShortcutIdentity("10", packageName, "open-app", hasNativeMessaging = false),
            )
        }
        val grouped = ConversationGrouping.All
        val queue = DeferredNotificationQueue(10, grouped)
        reports.forEach { queue.put(it) }
        assertEquals(reports, queue.ready { true })
        assertEquals(reports, reports.distinctBy { grouped.threadIdentity(it) ?: "key:${it.key}" })
        assertFalse(grouped.combines(reports.first(), reports.last()))
    }

    @Test fun genuineNativeMessagesKeepTheirExplicitConversationShortcut() {
        val thread = conversationShortcutIdentity("10", first.packageName, "thread", hasNativeMessaging = true)
        val before = first.copy(conversationId = thread)
        assertEquals("10:${first.packageName}:thread", thread)
        assertTrue(ConversationGrouping.All.combines(before, before.copy(key = "new-message")))
        assertNull(conversationShortcutIdentity("10", first.packageName, "thread", hasNativeMessaging = false))
        assertNull(conversationShortcutIdentity("10", first.packageName, "", hasNativeMessaging = true))
    }

    @Test fun conversationGroupingNeverJoinsDifferentAppsOrOngoingAlerts() {
        val grouping = ConversationGrouping.All
        val one = first.copy(conversationId = "thread")
        val another = one.copy(packageName = "another.app", key = "another")
        val ongoing = one.copy(ongoing = true)
        assertFalse(grouping.combines(one, another))
        assertFalse(grouping.combines(one, ongoing))
        assertTrue(grouping.threadIdentity(one) != grouping.threadIdentity(another))
    }

    @Test fun overflowKeepsNotificationExitAnimationWithoutAnimatingEntry() {
        val icons = (1..4).map { StackIcon(it.toString(), animateVisibility = false, animateRemoval = true) {} }
        val visible = queueVisible(icons, 3, QueueOverflow.Number)
        assertEquals(listOf("1", "2"), visible.take(2).map { it.key })
        assertFalse(visible.last().animateVisibility)
        assertTrue(visible.last().animateRemoval)
        assertFalse(StackIcon("static", animateVisibility = false) {}.animateRemoval)
    }

    @Test fun removedNotificationCannotBeDeliveredAfterExtraction() {
        val gate = NotificationDeliveryGate()
        val messenger = gate.begin(first.key)
        val other = gate.begin("other")
        gate.invalidate(first.key)
        assertFalse(gate.finish(first.key, messenger))
        assertTrue(gate.finish("other", other))
    }

    @Test fun reusedNotificationKeyAcceptsOnlyNewPendingWorkAfterRemoval() {
        val gate = NotificationDeliveryGate()
        val stale = gate.begin(first.key)
        gate.invalidate(first.key)
        val fresh = gate.begin(first.key)
        assertFalse(gate.finish(first.key, stale))
        assertTrue(gate.finish(first.key, fresh))
        assertFalse(gate.finish(first.key, fresh))
    }

    @Test fun multiplePendingMessagesKeepTheirIndependentDeliveries() {
        val gate = NotificationDeliveryGate()
        val firstMessage = gate.begin(first.key)
        val secondMessage = gate.begin(first.key)
        assertTrue(gate.finish(first.key, firstMessage))
        assertTrue(gate.finish(first.key, secondMessage))
    }

    @Test fun reconnectInvalidatesAllPendingDeliveries() {
        val gate = NotificationDeliveryGate()
        val old = gate.begin(first.key)
        gate.clear()
        val fresh = gate.begin(first.key)
        assertFalse(gate.finish(first.key, old))
        assertTrue(gate.finish(first.key, fresh))
    }

    @Test fun delayedOtpCannotDismissNewPostOrDifferentCode() {
        val otp = first.copy(otpCode = "123456", sourcePostTime = 100L)
        assertTrue(otp.matchesCopiedOtp(100L, "123456"))
        assertFalse(otp.matchesCopiedOtp(101L, "123456"))
        assertFalse(otp.matchesCopiedOtp(100L, "987654"))
        assertFalse(otp.matchesCopiedOtp(100L, null))
        assertFalse(first.copy(otpCode = "123456").matchesCopiedOtp(100L, "123456"))
    }

    @Test fun singlePopupDoesNotLimitHubCapacity() {
        assertEquals(200, notificationQueueLimit(true, false, 20, 200))
        assertEquals(200, notificationQueueLimit(true, true, 20, 200))
        assertEquals(1, notificationQueueLimit(false, false, 20, 200))
        assertEquals(20, notificationQueueLimit(false, true, 20, 200))
    }

    @Test fun quietKeyReplacementTransfersSeenStateWithoutMarkingNewMessages() {
        val seen = mutableSetOf("old", "other")
        seen.transferSeenKey("old", "replacement")
        seen.transferSeenKey("unseen", "new")
        assertEquals(setOf("replacement", "other"), seen)
    }

    @Test fun reconnectPrunesOnlyMissingAndroidKeysAndPreservesSimulation() {
        val alerts = listOf(first, first.copy(key = "other"), first.copy(key = "simulated_demo"))
        assertEquals(listOf("chat"), alerts.missingAndroidKeys(setOf("other")))
        assertEquals(listOf("chat", "other"), alerts.missingAndroidKeys(emptySet()))
        assertTrue(alerts.missingAndroidKeys(null).isEmpty())
    }

    @Test fun panelClearsOnlyRequestedDismissibleNotificationsStillVisible() {
        val other = first.copy(key = "other")
        val protected = first.copy(key = "protected", clearable = false)
        val ongoing = first.copy(key = "ongoing", ongoing = true)
        val hidden = first.copy(key = "hidden")
        val requested = listOf(first, protected, ongoing, hidden, other)
        val visible = listOf(first, protected, ongoing, other, first.copy(key = "new"))
        assertEquals(listOf("chat", "other"), requested.panelClearKeys(visible))
        assertEquals(listOf("other"), listOf(other).panelClearKeys(visible))
        assertTrue(listOf(first).panelClearKeys(listOf(first.copy(title = "Updated"))).isEmpty())
    }

    @Test fun panelRowTapTogglesInlineDetailsWithoutSelectingANotification() {
        assertEquals("chat", togglePanelExpandedKey(null, "chat"))
        assertNull(togglePanelExpandedKey("chat", "chat"))
        assertEquals("other", togglePanelExpandedKey("chat", "other"))
    }

    @Test fun shadeOnlyAndHiddenEntriesDoNotDisplaceTheVisibleSelection() {
        val silent = first.copy(key = "silent", isSilent = true)
        val hidden = first.copy(packageName = "hidden", key = "hidden")
        val queue = listOf(silent, hidden, first)
        val projected = NotificationView.project(queue, 0, include = { !it.isSilent }) {
            if (it.packageName == "hidden") Presentation.HIDDEN else Presentation.LINE
        }
        assertEquals(NotificationView(listOf(first), Presentation.LINE, first), projected)
        assertEquals(silent, NotificationView.project(queue, 0) { Presentation.NORMAL }.selected)
    }

    @Test fun projectionResolvesEachAlertOnceAndKeepsTheSelectedStyle() {
        val mail = first.copy(packageName = "mail", key = "mail")
        val queue = listOf(first, mail, first.copy(key = "later"))
        var evaluations = 0
        val view = NotificationView.project(queue, 1) { alert ->
            evaluations++
            if (alert.packageName == "mail") Presentation.LINE else Presentation.COMPACT
        }
        assertEquals(queue.size, evaluations)
        assertEquals(NotificationView(queue, Presentation.LINE, mail), view)
        val missing = NotificationView.project(queue, queue.size) { Presentation.EXPANDED }
        assertEquals(NotificationView(queue, Presentation.EXPANDED, first), missing)
    }

    @Test fun longestOverlapAllowsMissingTimesButKeepsDistinctTimedMessages() {
        val previous = first.copy(conversationMessages = listOf(
            ConversationMessage("Hi", 1L), ConversationMessage("Hi"),
        ))
        val incoming = first.copy(conversationMessages = listOf(
            ConversationMessage("Hi", 1L), ConversationMessage("Hi"), ConversationMessage("Next"),
        ))
        assertEquals(incoming.conversationMessages, incoming.withConversationHistory(previous, true).conversationMessages)
        val later = incoming.copy(conversationMessages = listOf(ConversationMessage("Hi", 2L), ConversationMessage("Hi")))
        assertEquals(previous.conversationMessages + ConversationMessage("Hi"),
            later.withConversationHistory(previous, true).conversationMessages)
    }

    @Test fun hidingTheOwnerKeepsOtherAppsAndRestoresWithoutReposting() {
        val mail = first.copy(packageName = "mail", key = "mail", hubOnly = true)
        val chat = first.copy(key = "chat2")
        val queue = listOf(first, mail, chat)
        val hidden = NotificationView.project(queue, 0) {
            if (it.packageName == first.packageName) Presentation.HIDDEN else Presentation.NORMAL
        }
        assertEquals(listOf(mail), hidden.visible)
        assertEquals(mail, hidden.selected)
        val restored = NotificationView.project(queue, 1) { Presentation.NORMAL }
        assertEquals(listOf(first, mail, chat), restored.visible)
        assertEquals(mail, restored.selected)
    }

    @Test fun enteringOwnerWhileItsAlertIsExpandedCollapsesInsteadOfSwitchingToQueuedAlert() {
        val mail = first.copy(packageName = "mail", key = "mail")
        val queue = listOf(first, mail)
        val visible: (ActiveNotificationAlert) -> Boolean = { it.packageName != first.packageName }
        val view = NotificationView.project(queue, 0) {
            if (it.packageName == first.packageName) Presentation.HIDDEN else Presentation.NORMAL
        }

        assertEquals(mail, view.selected)
        assertTrue(shouldCollapseHiddenNotification(showing = true, hidden = !visible(first)))
        assertFalse(shouldCollapseHiddenNotification(showing = true, hidden = !visible(mail)))
        assertFalse(shouldCollapseHiddenNotification(showing = false, hidden = !visible(first)))
    }

    @Test fun unchangedForegroundRulesKeepTheSameViewAndHiddenEntriesCannotAdvance() {
        val mail = first.copy(packageName = "mail", key = "mail")
        val queue = listOf(first, mail)
        fun view(owner: String) = NotificationView.project(queue, 0) {
            if (it.packageName == owner) Presentation.HIDDEN else Presentation.COMPACT
        }
        assertEquals(view("video"), view("game"))
        assertEquals(1, queue.nextUnseenIndex(0, emptySet()) { it.packageName != first.packageName })
        assertNull(queue.nextUnseenIndex(0, setOf("mail")) { it.packageName != first.packageName })
    }

    @Test fun fullyHiddenStackReturnsWithoutResurrectingRemovedAlerts() {
        val queue = mutableListOf(first, first.copy(key = "other"))
        val hidden = NotificationView.project(queue, 0) { Presentation.HIDDEN }
        assertNull(hidden.selected)
        assertTrue(hidden.visible.isEmpty())
        queue.removeAt(0)
        val restored = NotificationView.project(queue, 0) { Presentation.NORMAL }
        assertEquals("other", restored.selected?.key)
        assertEquals(1, restored.visible.size)
    }

    @Test fun changedSnapshotAtSameTimeIsAnEditButAnOlderOneIsIgnored() {
        val filter = NotificationRepostFilter
        assertEquals(NotificationRepostFilter.Update.EDIT, filter.classifyMessage(20L, 20L, false))
        assertEquals(NotificationRepostFilter.Update.REPOST, filter.classifyMessage(19L, 20L, false))
        assertEquals(NotificationRepostFilter.Update.REPOST, filter.classifyMessage(20L, 20L, true))
        assertEquals(NotificationRepostFilter.Update.NEW, filter.classifyMessage(21L, 20L, true))
    }

    @Test fun sameTimeAppendPassesRepostFilterAndReopensOnlyOnce() {
        val filter = NotificationRepostFilter
        assertEquals(NotificationRepostFilter.Update.NEW, filter.classifyMessage(20L, 20L, true, 2, 1))
        assertEquals(NotificationRepostFilter.Update.REPOST, filter.classifyMessage(20L, 20L, true, 2, 2))
        val hi = ConversationMessage("Hi", 20L, "Alice")
        val old = first.copy(latestMessageTimestamp = 20L, conversationMessages = listOf(hi))
        for (message in listOf(hi, hi.copy(text = "Bye"), hi.copy(senderId = "Bob"))) {
            val next = old.copy(conversationMessages = listOf(hi, message))
            assertTrue(next.shouldReopenAfter(old, wasShown = true, allowRepeat = false))
            val merged = next.withConversationHistory(old, append = true)
            assertEquals(next.conversationMessages, merged.conversationMessages)
            assertFalse(next.isNewConversationMessageAfter(merged))
            assertEquals(merged.conversationMessages, next.withConversationHistory(merged, true).conversationMessages)
        }
    }

    @Test fun slidingWindowKeepsTiedMessagesBeforeANewerOne() {
        val hi = ConversationMessage("Hi", 20L)
        val old = first.copy(conversationMessages = listOf(ConversationMessage("Earlier", 10L), hi))
        val next = first.copy(conversationMessages = listOf(hi, hi, ConversationMessage("Later", 21L)))
        assertEquals(old.conversationMessages + next.conversationMessages.drop(1),
            next.withConversationHistory(old, true).conversationMessages)
    }

    @Test fun editsMatchTheSenderWhenTwoMessagesShareATime() {
        val alice = ConversationMessage("Alice: Hi", 10L, "Alice")
        val bob = ConversationMessage("Bob: Hi", 10L, "Bob")
        val old = first.copy(conversationMessages = listOf(alice, bob))
        val edited = bob.copy(text = "Bob: Hello")
        val next = first.copy(conversationMessages = listOf(edited))
        assertEquals(listOf(alice, edited), next.withConversationHistory(old, false).conversationMessages)
    }

    @Test fun editingEarlierMessagePreservesNewerMessageAndDoesNotReopen() {
        val original = ConversationMessage("15", 10L, "Alice")
        val reply = ConversationMessage("OK", 11L, "Bob")
        val old = first.copy(conversationMessages = listOf(original, reply), latestMessageTimestamp = 11L)
        val edited = original.copy(text = "20")
        val next = old.copy(conversationMessages = listOf(edited, reply))
        assertFalse(next.isNewConversationMessageAfter(old))
        assertEquals(listOf(edited, reply), next.withConversationHistory(old, false).conversationMessages)
    }

    @Test fun restampedEditReplacesOnlyTheChangedMessageWithoutReopening() {
        val anchor = ConversationMessage("When?", 10L, "Bob")
        val original = ConversationMessage("15", 20L, "Alice")
        val old = first.copy(latestMessageTimestamp = 20L, conversationMessages = listOf(anchor, original))
        val edited = original.copy(text = "20", timestamp = 30L)
        val next = old.copy(text = "20", latestMessageTimestamp = 30L, conversationMessages = listOf(anchor, edited))
        assertFalse(next.shouldReopenAfter(old, wasShown = true, allowRepeat = false))
        for (append in listOf(false, true)) {
            val merged = next.withConversationHistory(old, append)
            assertEquals(listOf(anchor, edited), merged.conversationMessages)
            assertEquals(merged, next.withConversationHistory(merged, append))
        }
        val sliding = next.copy(conversationMessages = listOf(original, edited))
        assertTrue(sliding.isNewConversationMessageAfter(old))
        assertEquals(listOf(anchor, original, edited), sliding.withConversationHistory(old, true).conversationMessages)
    }

    @Test fun restampedEditInLargerNativeSnapshotDoesNotDuplicateHistory() {
        val older = ConversationMessage("Older context", 1L, "Bob")
        val anchor = ConversationMessage("Question", 10L, "Bob")
        val original = ConversationMessage("15", 20L, "Alice")
        val reply = ConversationMessage("OK", 30L, "Bob")
        val previous = first.copy(latestMessageTimestamp = 30L, conversationMessages = listOf(anchor, original, reply))
        val revised = original.copy(text = "20", timestamp = 40L)
        val update = previous.copy(text = "20", latestMessageTimestamp = 40L,
            conversationMessages = listOf(older, anchor, revised, reply))
        val expected = listOf(anchor, revised, reply)

        assertFalse(update.shouldReopenAfter(previous, wasShown = true, allowRepeat = true))
        for (append in listOf(false, true)) {
            val merged = update.withConversationHistory(previous, append)
            assertEquals(expected, merged.conversationMessages)
            assertEquals(expected, update.withConversationHistory(merged, append).conversationMessages)
        }
    }

    @Test fun largerNativeSnapshotCanContainAnEditAndARealReply() {
        val older = ConversationMessage("Older context", 1L, "Bob")
        val anchor = ConversationMessage("Question", 10L, "Bob")
        val original = ConversationMessage("15", 20L, "Alice")
        val previous = first.copy(latestMessageTimestamp = 20L, conversationMessages = listOf(anchor, original))
        val revised = original.copy(text = "20", timestamp = 30L)
        val reply = ConversationMessage("OK", 40L, "Bob")
        val update = previous.copy(latestMessageTimestamp = 40L,
            conversationMessages = listOf(older, anchor, revised, reply))

        assertTrue(update.shouldReopenAfter(previous, wasShown = true, allowRepeat = true))
        assertEquals(listOf(anchor, revised, reply), update.withConversationHistory(previous, true).conversationMessages)
        assertEquals(listOf(anchor, revised), update.withConversationHistory(previous, false).conversationMessages)
    }

    @Test fun largerSnapshotKeepsANewMessageWhenThePreviousWindowIsUnchanged() {
        val older = ConversationMessage("Older context", 1L, "Bob")
        val anchor = ConversationMessage("Question", 10L, "Bob")
        val original = ConversationMessage("Hello", 20L, "Alice")
        val previous = first.copy(latestMessageTimestamp = 20L, conversationMessages = listOf(anchor, original))
        val next = original.copy(timestamp = 30L)
        val update = previous.copy(latestMessageTimestamp = 30L,
            conversationMessages = listOf(older, anchor, original, next))

        assertTrue(update.shouldReopenAfter(previous, wasShown = true, allowRepeat = false))
        assertEquals(listOf(anchor, original, next), update.withConversationHistory(previous, true).conversationMessages)
    }

    @Test fun restampedEarlierMessageIsNotAppendedAgainWithTheNextReply() {
        val original = ConversationMessage("15", 10L, "Alice")
        val reply = ConversationMessage("OK", 20L, "Bob")
        val old = first.copy(conversationMessages = listOf(original, reply), latestMessageTimestamp = 20L)
        val edited = original.copy(text = "20", timestamp = 30L)
        val correction = old.copy(conversationMessages = listOf(edited, reply), latestMessageTimestamp = 30L)
        val merged = correction.withConversationHistory(old, false)
        assertEquals(correction, merged)
        val next = correction.copy(
            conversationMessages = listOf(edited, reply, ConversationMessage("Thanks", 40L, "Bob")),
            latestMessageTimestamp = 40L,
        )
        assertEquals(next, next.withConversationHistory(merged, true))
    }

    @Test fun editCanDisambiguateTwoMessagesFromOneSenderInTheSameTick() {
        val a = ConversationMessage("One", 10L, "Alice")
        val b = a.copy(text = "Twp")
        val old = first.copy(conversationMessages = listOf(a, b), latestMessageTimestamp = 10L)
        val next = old.copy(conversationMessages = listOf(a, b.copy(text = "Two")))
        assertEquals(next, next.withConversationHistory(old, false))
    }

    @Test fun nativeWindowWithoutTimestampsCanReplaceLastMessage() {
        val old = first.copy(conversationMessages = listOf(ConversationMessage("Hi"), ConversationMessage("15")))
        val next = old.copy(text = "20", conversationMessages = listOf(ConversationMessage("Hi"), ConversationMessage("20")))
        assertFalse(next.isNewConversationMessageAfter(old))
        assertEquals(next.conversationMessages, next.withConversationHistory(old, true).conversationMessages)
    }

    @Test fun identicalMessagesAtDifferentTimesSurviveAnEditAndAppend() {
        val old = first.copy(conversationMessages = listOf(ConversationMessage("typo", 1L)))
        val next = first.copy(conversationMessages = listOf(ConversationMessage("Hi", 1L), ConversationMessage("Hi", 2L)))
        assertEquals(next.conversationMessages, next.withConversationHistory(old, true).conversationMessages)
    }

    @Test
    fun newMessageCanReuseThePreviousTextAndKey() {
        val previous = first.copy(latestMessageTimestamp = 100L)
        val next = previous.copy(latestMessageTimestamp = 200L)

        assertTrue(next.isNewConversationMessageAfter(previous))
    }

    @Test
    fun sameOrOlderMessageDoesNotReopenTheIsland() {
        val previous = first.copy(latestMessageTimestamp = 200L)

        assertFalse(previous.copy(text = "Edited").isNewConversationMessageAfter(previous))
        assertFalse(previous.copy(latestMessageTimestamp = 100L).isNewConversationMessageAfter(previous))
    }

    @Test
    fun changedTextCanReopenWhenTheAppOmitsMessageTimestamps() {
        assertTrue(first.copy(text = "Second message").isNewConversationMessageAfter(first))
        assertFalse(first.copy(timestamp = first.timestamp + 100L).isNewConversationMessageAfter(first))
    }

    @Test
    fun ongoingAndNonConversationUpdatesDoNotReopenTheIsland() {
        assertFalse(first.copy(ongoing = true, text = "Updated").isNewConversationMessageAfter(first))
        assertFalse(first.copy(isConversation = false, text = "Updated").isNewConversationMessageAfter(first))
    }

    @Test
    fun changedOrdinaryNotificationCanReopenWhenItsAppReusesTheKey() {
        val previous = first.copy(isConversation = false)

        assertTrue(previous.copy(text = "Another alert").hasNewPopupContentAfter(previous))
        assertTrue(previous.copy(expandedText = "More details").hasNewPopupContentAfter(previous))
        assertFalse(previous.copy(timestamp = previous.timestamp + 100L).hasNewPopupContentAfter(previous))
        assertFalse(previous.copy(key = "different", text = "Another alert").hasNewPopupContentAfter(previous))
        assertFalse(previous.copy(ongoing = true, text = "Another alert").hasNewPopupContentAfter(previous))
    }

    @Test
    fun shownNotificationOnlyReopensWhenRepeatsAreAllowed() {
        val previous = first.copy(isConversation = false)
        val updated = previous.copy(text = "Another alert")

        assertFalse(updated.shouldReopenAfter(previous, wasShown = true, allowRepeat = false))
        assertTrue(updated.shouldReopenAfter(previous, wasShown = true, allowRepeat = true))
        assertTrue(updated.shouldReopenAfter(previous, wasShown = false, allowRepeat = false))
    }

    @Test
    fun newConversationNotificationCanReopenAfterEarlierMessageWasShown() {
        val previous = first.copy(conversationId = "thread")
        val next = previous.copy(key = "new-message", text = "New message", latestMessageTimestamp = 200L)

        assertTrue(next.shouldReopenAfter(previous, wasShown = true, allowRepeat = false))
    }

    @Test
    fun newMessageCanReopenWhenConversationReusesItsNotificationKey() {
        val previous = first.copy(conversationId = "thread", latestMessageTimestamp = 100L)
        val next = previous.copy(text = "New message", latestMessageTimestamp = 200L)

        assertTrue(next.shouldReopenAfter(previous, wasShown = true, allowRepeat = false))
    }

    @Test
    fun appendingMessagesUsesNativeHistoryWithoutRepeatingEarlierMessages() {
        val previous = first.copy(
            latestMessageTimestamp = 200L,
            conversationMessages = listOf(ConversationMessage("Hi", 200L)),
        )
        val newer = previous.copy(
            text = "Hi",
            latestMessageTimestamp = 300L,
            conversationMessages = listOf(
                ConversationMessage("Older message", 100L),
                ConversationMessage("Hi", 200L),
                ConversationMessage("Hi", 300L),
            ),
        )

        val grouped = newer.withConversationHistory(previous, append = true)
        assertEquals(listOf(ConversationMessage("Hi", 200L), ConversationMessage("Hi", 300L)), grouped.conversationMessages)
    }

    @Test
    fun fallbackAppendsChangedTextButQuietUpdatesLeaveTheHistoryInPlace() {
        val second = first.copy(text = "How are you?").withConversationHistory(first, append = true)
        val quiet = second.copy(text = "System update").withConversationHistory(second, append = false)

        assertEquals(listOf("Hi", "How are you?"), second.conversationMessages.map { it.text })
        assertEquals(second.conversationMessages, quiet.conversationMessages)
    }

    @Test
    fun explicitThreadIdCanMatchAcrossAndroidKeysButTitlesAloneCannot() {
        val thread = first.copy(conversationId = "10:com.facebook.orca:conversation-1")
        val newer = thread.copy(key = "replacement", text = "New")

        assertTrue(newer.isSameConversation(thread))
        assertTrue(newer.isNewConversationMessageAfter(thread))
        assertFalse(newer.copy(conversationId = null).isSameConversation(thread))
        assertFalse(newer.copy(conversationId = "11:com.facebook.orca:conversation-1").isSameConversation(thread))
        assertEquals("replacement", newer.withConversationHistory(thread, append = true).key)
    }

    @Test
    fun historyKeepsTheNewestTwelveMessages() {
        val grouped = (1..15).fold(first) { previous, number ->
            first.copy(text = "Message $number").withConversationHistory(previous, append = true)
        }
        assertEquals((4..15).map { "Message $it" }, grouped.conversationMessages.map { it.text })
    }

    @Test
    fun reusedKeyCannotMergeDifferentThreads() {
        val old = first.copy(conversationId = "A")
        val incoming = first.copy(conversationId = "B")
        assertFalse(incoming.isSameConversation(old))
        assertTrue(incoming.shouldReopenAfter(old, wasShown = true, allowRepeat = false))
        assertEquals(incoming, incoming.withConversationHistory(old, append = true))
    }

    @Test
    fun pendingPopupSkipsArchivedAndSeenEntriesEvenAfterRemoval() {
        val archived = first.copy(key = "archived", hubOnly = true)
        val seen = setOf(first.key)
        val queue = listOf(first.copy(key = "waiting"), first, archived)
        assertEquals(0, queue.nextUnseenIndex(1, seen))
        assertNull(queue.drop(1).nextUnseenIndex(0, seen))
        assertNull(emptyList<ActiveNotificationAlert>().nextUnseenIndex(0, seen))
    }

    @Test
    fun overflowKeepsCurrentAndNewlyAppendedAlert() {
        val queue = listOf(first, first.copy(hubOnly = true), first.copy(key = "new"))
        assertEquals(1, queue.evictionIndex(0, preserveNewest = true))
        assertEquals(0, queue.evictionIndex(1, preserveNewest = true))
        assertEquals(1, queue.evictionIndex(2, preserveNewest = false))
    }

    @Test
    fun incomingNotificationsDoNotDisplaceHeldCard() {
        val strip = NotificationStrip(ConversationGrouping.None)
        val second = first.copy(key = "second")
        val third = first.copy(key = "third")
        strip.update(listOf(first), open = false)
        val pair = strip.update(listOf(second, first), open = true)
        assertEquals(listOf(first, second), pair)
        val ranked = listOf(third, second, first)
        assertEquals(listOf(first, second, third), strip.update(ranked, true))
        assertEquals(listOf(first, third), strip.update(listOf(third, first), true))
        strip.clear()
        assertEquals(ranked, strip.update(ranked, true))
    }

    @Test
    fun updatedThreadKeepsItsSlotAndUsesNewContent() {
        val strip = NotificationStrip(ConversationGrouping.All)
        val chat = first.copy(conversationId = "thread")
        val other = first.copy(key = "other")
        strip.update(listOf(other, chat), true)
        val fresh = chat.copy(key = "replacement", text = "New")
        assertEquals(listOf(other, fresh), strip.update(listOf(fresh, other), true))
        assertEquals(listOf(fresh, other), strip.update(listOf(fresh, other), false))
    }

    @Test fun bubbleModesPreserveDefaultAlertsAndRespectLockState() {
        assertEquals(BubbleDisposition.SHOW, bubblePolicy(null, true, true))
        assertEquals(BubbleDisposition.SHOW, bubblePolicy("show", true, true))
        assertEquals(BubbleDisposition.HIDE, bubblePolicy("open", true, true))
        assertEquals(BubbleDisposition.SHOW, bubblePolicy("open", false, true))
        assertEquals(BubbleDisposition.HUB_ONLY, bubblePolicy("all", false, true))
        assertEquals(BubbleDisposition.SHOW, bubblePolicy("all", false, false))
        assertEquals(BubbleDisposition.HIDE, bubblePolicy("all", true, true))
    }
    @Test fun groupedHubIconsAndExpandedRowsKeepTheSameOrderWhileOpen() {
        val a = first.copy(key = "a")
        val b = first.copy(key = "b")
        val c = first.copy(key = "c")
        val fresh = first.copy(key = "new")
        val order = StableNotificationOrder()
        val collapsed = order.update(listOf("group" to listOf(a, b), "single" to listOf(c)), false) { it.first }
        val expanded = order.update(listOf("single" to listOf(c), "group" to listOf(a, b)), true) { it.first }
        assertEquals(collapsed.map { it.first }, expanded.map { it.first })
        assertEquals(listOf(a, b, c), notificationDisplayRows(expanded.map { it.second }, listOf(c, b, a)))
        val updated = order.update(listOf("single" to listOf(c), "group" to listOf(fresh, b)), true) { it.first }
        assertEquals(listOf(fresh, b, c), notificationDisplayRows(updated.map { it.second }, listOf(c, b, fresh)))
    }

    @Test fun stableHubOrderRemovesMissingGroupsAndAppendsNewGroupsUntilClosed() {
        val order = StableNotificationOrder()
        assertEquals(listOf("a", "b", "c"), order.update(listOf("a", "b", "c"), false) { it })
        assertEquals(listOf("a", "c", "d"), order.update(listOf("d", "c", "a"), true) { it })
        assertEquals(listOf("d", "c", "a"), order.update(listOf("d", "c", "a"), false) { it })
    }

    @Test fun expandedRowsAppendOnlyNotificationsWithoutHubIcons() {
        val a = first.copy(key = "a")
        val b = first.copy(key = "b")
        val c = first.copy(key = "c")
        assertEquals(listOf(b, a, c), notificationDisplayRows(listOf(listOf(b, a)), listOf(c, a, b)))
    }

    @Test fun manualAdvanceFollowsTheDisplayedRowAndWraps() {
        val a = first.copy(key = "a")
        val b = first.copy(key = "b", hubOnly = true)
        val c = first.copy(key = "c")
        val row = notificationDisplayRows(listOf(listOf(c, b), listOf(a)), listOf(a, b, c))
        assertEquals(b, row.nextDisplayedNotification("c"))
        assertEquals(a, row.nextDisplayedNotification("b"))
        assertEquals(c, row.nextDisplayedNotification("a"))
        assertNull(listOf(a).nextDisplayedNotification("a"))
        assertNull(emptyList<ActiveNotificationAlert>().nextDisplayedNotification("missing"))
    }

    @Test fun restampedEditsWithAnUnchangedAnchorNeverDuplicateOrReopenArchivedConversation() {
        val a = ConversationMessage("Before", 10L, "Alice")
        val b = ConversationMessage("Typo", 20L, "Alice")
        val c = ConversationMessage("Wrong", 30L, "Bob")
        val old = first.copy(hubOnly = true, latestMessageTimestamp = 30L, conversationMessages = listOf(a, b, c))
        val revised = old.copy(hubOnly = false, latestMessageTimestamp = 50L,
            conversationMessages = listOf(a, b.copy(text = "Fixed", timestamp = 40L), c.copy(text = "Right", timestamp = 50L)))
        assertFalse(revised.shouldReopenAfter(old, wasShown = true, allowRepeat = true))
        assertEquals(revised.conversationMessages, revised.withConversationHistory(old, append = true).conversationMessages)
        assertEquals(revised.conversationMessages, revised.withConversationHistory(old, append = false).conversationMessages)
    }

    @Test fun explicitEditNeverReopensAndReplacesUntimedLastMessage() {
        val old = first.copy(hubOnly = true, conversationMessages = listOf(ConversationMessage("Earlier"), ConversationMessage("Typo")))
        val edited = old.copy(hubOnly = false, editOnly = true, text = "Fixed", conversationMessages = listOf(ConversationMessage("Fixed")))
        assertFalse(edited.shouldReopenAfter(old, wasShown = true, allowRepeat = true))
        assertEquals(listOf(ConversationMessage("Earlier"), ConversationMessage("Fixed")),
            edited.withConversationHistory(old, append = false).conversationMessages)
    }

    @Test fun expandingAnIconKeepsLastCompactOrderEvenWhenDynamicRankChanges() {
        val twitter = first.copy(key = "twitter", packageName = "com.twitter.android", isConversation = false)
        val messenger = first.copy(key = "messenger")
        val order = StableNotificationOrder()
        assertEquals(listOf(twitter, messenger), order.update(listOf(twitter, messenger), false) { it.key })
        assertEquals(listOf(twitter, messenger), order.update(listOf(messenger, twitter), true) { it.key })
        assertEquals(listOf(messenger, twitter), order.update(listOf(messenger, twitter), false) { it.key })
    }

    @Test fun expandedTextUsesFullNativeMessageWithoutDuplicatingHistory() {
        val long = "A long message " + "more content ".repeat(120)
        val alert = first.copy(text = "A long message…", conversationMessages = listOf(ConversationMessage(long)))
        assertEquals(long, alert.readableNotificationText(alert.text, false))
        val grouped = alert.copy(expandedText = long, conversationMessages = listOf(ConversationMessage("Earlier"), ConversationMessage(alert.text)))
        assertEquals("Earlier\n$long", grouped.readableNotificationText(grouped.text, true))
        assertEquals("Another message", alert.copy(expandedText = "Another message").readableNotificationText(alert.text, false))
        assertEquals(alert.text, alert.copy(conversationMessages = emptyList()).readableNotificationText(alert.text, false))
    }

}

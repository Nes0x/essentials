package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.isNewConversationMessageAfter
import com.sameerasw.essentials.domain.model.hasNewPopupContentAfter
import com.sameerasw.essentials.domain.model.ConversationMessage
import com.sameerasw.essentials.domain.model.isSameConversation
import com.sameerasw.essentials.domain.model.shouldReopenAfter
import com.sameerasw.essentials.domain.model.withConversationHistory
import com.sameerasw.essentials.island.plugins.notifications.nextUnseenIndex
import com.sameerasw.essentials.island.plugins.notifications.evictionIndex
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}

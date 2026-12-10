package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.isNewConversationMessageAfter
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
}

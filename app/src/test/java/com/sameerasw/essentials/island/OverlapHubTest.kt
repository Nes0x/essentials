package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.QueueOverflow
import com.sameerasw.essentials.island.ui.overlapMinFactor
import com.sameerasw.essentials.island.ui.overlapOverflow
import com.sameerasw.essentials.island.ui.overlapSlots
import com.sameerasw.essentials.island.ui.queueVisible
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlapHubTest {
    private fun icon(key: String, width: Float = 1f) = StackIcon(key, widthFactor = width) {}
    private val hub = listOf(icon("media", 2.2f), icon("n1"), icon("n2"), icon("n3"))

    @Test fun counterNeverReplacesTheLead() = assertEquals(1, overlapSlots(hub, 1))

    @Test fun singleIconNeedsOneSlot() = assertEquals(1, overlapSlots(listOf(icon("media", 2.2f)), 1))

    @Test fun minWidthIsLeadPlusCounter() = assertEquals(3.05f, overlapMinFactor(hub), 0.001f)

    @Test fun notificationOverflowDoesNotFlashWhenMixedWithMedia() {
        val chat = StackIcon("chat", animateVisibility = false) {}
        val mixed = listOf(icon("media"), chat, icon("progress"))
        for (overflow in listOf(QueueOverflow.Number, QueueOverflow.Dot)) {
            val shown = queueVisible(mixed, 2, overflow)
            assertEquals(true, shown.first().animateVisibility)
            assertEquals(false, shown.last().animateVisibility)
        }
    }

    @Test fun otherSourcesKeepTheirTransitions() {
        assertEquals(true, queueVisible(hub, 2, QueueOverflow.Number).last().animateVisibility)
    }

    @Test fun noRoomShowsLeadOnly() {
        assertEquals(1, overlapSlots(hub, 0))
        assertEquals(QueueOverflow.None, overlapOverflow(0, QueueOverflow.Number))
    }
}

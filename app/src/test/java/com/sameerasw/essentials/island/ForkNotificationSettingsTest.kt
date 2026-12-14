package com.sameerasw.essentials.island

import com.sameerasw.essentials.data.repository.ForkNotificationSettings as Settings
import com.sameerasw.essentials.services.BubbleDisposition
import com.sameerasw.essentials.services.bubblePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ForkNotificationSettingsTest {
    @Test fun persistedKeysRemainCompatibleWithBackups() {
        assertEquals("island_display_rules_v1", Settings.DISPLAY_RULES)
        assertEquals("island_bubbles", Settings.BUBBLES)
        assertEquals("island_notif_touch_pause", Settings.TOUCH_PAUSE)
        assertEquals("island_notif_durations", Settings.DURATIONS)
        assertEquals("island_notif_conversations", Settings.CONVERSATIONS)
        assertEquals("island_notif_hub_panel", Settings.HUB_PANEL)
        assertEquals("island_notif_skip_shown", Settings.SKIP_SHOWN)
        assertEquals("island_notif_keep_reading", Settings.KEEP_READING)
    }

    @Test fun missingPreferencesKeepOriginalDefaults() {
        assertEquals(true, Settings.DEFAULT_TOUCH_PAUSE)
        assertEquals(false, Settings.DEFAULT_CONVERSATIONS)
        assertEquals(false, Settings.DEFAULT_HUB_PANEL)
        assertEquals(true, Settings.DEFAULT_SKIP_SHOWN)
        assertEquals(false, Settings.DEFAULT_KEEP_READING)
        assertEquals("show", Settings.bubbleMode(null))
    }

    @Test fun pickerOrderMatchesLabelsAndUnknownModesShowAlerts() {
        assertEquals(listOf("show", "open", "all"), Settings.bubbleModes)
        Settings.bubbleModes.forEach { assertEquals(it, Settings.bubbleMode(it)) }
        assertEquals("show", Settings.bubbleMode("unknown"))
        assertEquals(BubbleDisposition.SHOW, bubblePolicy("unknown", true, true))
    }

    @Test fun suppressionTakesPriorityOverHubAndLockState() {
        for (unlocked in listOf(true, false)) {
            for (mode in listOf("open", "all")) {
                assertEquals(BubbleDisposition.HIDE, bubblePolicy(mode, true, unlocked))
            }
        }
        assertEquals(BubbleDisposition.SHOW, bubblePolicy("all", false, false))
        assertEquals(BubbleDisposition.HUB_ONLY, bubblePolicy("all", false, true))
    }

    @Test fun invalidTimeoutsDoNotDiscardValidApps() {
        val valid = mapOf("example.a" to 2000L, "example.b" to 60000L)
        val mixed = valid + mapOf("example.c" to 1999L, "example.d" to 60001L)
        assertEquals(valid, Settings.validDurations(mixed))
        assertEquals(2f..60f, Settings.durationSeconds)
    }
}

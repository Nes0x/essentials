package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.island.model.*
import com.sameerasw.essentials.island.plugins.notifications.isNewArrival
import com.sameerasw.essentials.island.plugins.notifications.notificationSlots
import com.sameerasw.essentials.island.plugins.notifications.panelClearKeys
import org.junit.Assert.*
import org.junit.Test

class NotificationOptionsTest {
    private val first = ActiveNotificationAlert("a", "mail", "Inbox", "Hello", null, null, timestamp = 10)
    private val second = first.copy(key = "b", text = "News")
    private val other = first.copy(key = "c", packageName = "chat")
    private val defaults = DisplayRule(
        RuleTarget(ScreenMode.ALWAYS, group = "notifications", source = "mail"),
        Presentation.COMPACT,
        grouping = NotificationGrouping.GROUP,
        options = NotificationOptions(GroupIcon.APP, ArrivalPulse.ALL, NotificationLayout.GROUPED, NotificationLayout.INDIVIDUAL),
    )

    @Test fun optionsUseAnOptionalStrictFlagAndLeaveLegacyEncodingIntact() {
        val old = "ALWAYS|notifications|mail||COMPACT|GROUP_NOTIFICATIONS"
        assertEquals(old, DisplayRule.read(old).single().encode())
        assertEquals(defaults, DisplayRule.read(defaults.encode()).single())
        val flag = defaults.options.encode()
        for (invalid in listOf("$old|VIEW:APP", "$old|$flag|$flag", "$old|VIEW:APP:UNKNOWN:DEFAULT:DEFAULT", "ALWAYS|media|||NORMAL|$flag")) {
            assertTrue(DisplayRule.read(invalid).isEmpty())
        }
    }

    @Test fun titleOverrideChangesOnlyPulseAndRespectsForegroundModePauseAndHide() {
        val urgent = defaults.copy(
            target = defaults.target.copy(
                mode = ScreenMode.FULLSCREEN, foreground = "video",
                notificationText = NotificationTextCondition(NotificationTextField.TITLE, NotificationTextMatch.EXACT, "Urgent"),
            ),
            options = NotificationOptions(pulse = ArrivalPulse.OFF),
        )
        fun resolve(rule: DisplayRule, fullscreen: Boolean = true, foreground: String = "video", title: String = "urgent") =
            IslandDisplayPolicy(listOf(defaults, rule)).notificationOptions(
                "mail", foreground, true, fullscreen, NotificationContent(title, "Urgent"),
            )
        assertEquals(defaults.options.copy(pulse = ArrivalPulse.OFF), resolve(urgent))
        assertEquals(defaults.options, resolve(urgent, fullscreen = false))
        assertEquals(defaults.options, resolve(urgent, foreground = "reader"))
        assertEquals(defaults.options, resolve(urgent, title = "Other"))
        assertEquals(defaults.options, resolve(urgent.copy(enabled = false)))
        assertEquals(defaults.options, resolve(urgent.copy(presentation = Presentation.HIDDEN)))
    }

    @Test fun groupTapCyclesAndOnlyTheChosenSurfaceCollapsesRows() {
        val rows = listOf(first, other, second)
        fun slots(mode: NotificationLayout) = notificationSlots(rows, { NotificationGrouping.DEFAULT }) { mode }
        val panel = slots(defaults.options.panel)
        assertEquals(listOf(first, second), panel.first().members)
        assertEquals("a", panel.first().nextKey("c"))
        assertEquals("b", panel.first().nextKey("a"))
        assertEquals("a", panel.first().nextKey("b"))
        assertEquals(listOf(other), panel.last().members)
        assertEquals(rows, slots(defaults.options.carousel).map { it.lead })
        assertEquals(rows, slots(NotificationLayout.DEFAULT).map { it.lead })
        val shown = slots(NotificationLayout.GROUPS_ONLY).flatMap { it.members }
        assertEquals(listOf("a", "b"), shown.panelClearKeys(rows))
        assertEquals(listOf("b"), shown.panelClearKeys(listOf(first.copy(text = "Edited"), second, other)))
    }

    @Test fun separateAndOngoingAlertsCannotMakeAGroupOrDisappearFromOtherLayouts() {
        val rows = listOf(first, second, first.copy(key = "service", ongoing = true))
        fun slots(mode: NotificationLayout) = notificationSlots(rows, {
            if (it === second) NotificationGrouping.SEPARATE else NotificationGrouping.GROUP
        }) { mode }
        assertTrue(slots(NotificationLayout.GROUPS_ONLY).isEmpty())
        assertEquals(rows, slots(NotificationLayout.GROUPED).map { it.lead })
        assertTrue(notificationSlots(listOf(first), { NotificationGrouping.GROUP }) { NotificationLayout.GROUPS_ONLY }.isEmpty())
    }

    @Test fun pulseModesAreIndependentAndEditsAndRepostsStayQuiet() {
        assertTrue(first.isNewArrival(null))
        assertTrue(first.copy(text = "New message").isNewArrival(first))
        assertFalse(first.copy(editOnly = true, text = "Correction").isNewArrival(first))
        assertFalse(first.copy(timestamp = 20).isNewArrival(first))
        for (grouped in listOf(false, true)) {
            assertTrue(ArrivalPulse.ALL.matches(grouped))
            assertFalse(ArrivalPulse.OFF.matches(grouped))
            assertFalse(ArrivalPulse.DEFAULT.matches(grouped))
            assertEquals(grouped, ArrivalPulse.GROUPS.matches(grouped))
            assertEquals(!grouped, ArrivalPulse.INDIVIDUAL.matches(grouped))
        }
    }
}

package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.*
import com.sameerasw.essentials.ui.features.display.replacing
import org.junit.Assert.*
import org.junit.Test

class RulePreviewTest {
    private val defaults = DisplayRule(
        RuleTarget(ScreenMode.ALWAYS, group = NOTIFICATION_RULE_GROUP),
        Presentation.LINE,
        options = NotificationOptions(pulse = ArrivalPulse.ALL),
    )
    private val override = DisplayRule(
        defaults.target.copy(source = "messages", mode = ScreenMode.BOTH),
        Presentation.COMPACT_INLINE, grouping = NotificationGrouping.SEPARATE, name = "Messages",
    )
    private val rules = listOf(defaults, override)

    @Test fun eachSelectedScreenUsesRuntimePriorityAndInheritedOptions() {
        val policy = IslandDisplayPolicy(rules)
        val source = PreviewSource(NOTIFICATION_RULE_GROUP, "messages", null)
        for (landscape in listOf(false, true)) for (fullscreen in listOf(false, true)) {
            val input = RulePreviewInput(source, PreviewScreen(landscape, fullscreen))
            val preview = policy.preview(input, IslandHiding())
            assertEquals(policy.resolve(source.group, source.source, null, landscape, fullscreen), preview.style)
            assertEquals(if (landscape && fullscreen) override.name else null, preview.name)
            assertEquals(defaults.options, preview.options)
            assertEquals(if (landscape && fullscreen) override.grouping else defaults.grouping, preview.grouping)
        }
    }

    @Test fun hiddenPreviewDoesNotAdvertiseNotificationActions() {
        val preview = IslandDisplayPolicy(rules).preview(
            RulePreviewInput(PreviewSource(NOTIFICATION_RULE_GROUP, "messages", null), PreviewScreen(true, true)),
            IslandHiding(fullscreen = true),
        )
        assertEquals(Presentation.HIDDEN, preview.style)
        assertEquals(NotificationOptions.Default, preview.options)
        assertEquals(NotificationGrouping.DEFAULT, preview.grouping)
    }

    @Test fun pauseEditReplaceAndDeleteRetainOrderAndOtherStoredFields() {
        val paused = override.copy(enabled = false)
        val updated = rules.replacing(override, paused)
        assertEquals(listOf(defaults, paused), updated)
        assertEquals(listOf(paused), updated.replacing(defaults, paused))
        assertEquals(listOf(defaults), updated.replacing(paused, null))
        assertEquals(rules, updated.replacing(null, override))
    }
}

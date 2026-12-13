package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class IslandDisplayPolicyTest {
    private val rules = listOf(
        DisplayRule(RuleTarget(ScreenMode.LANDSCAPE), Presentation.COMPACT),
        DisplayRule(RuleTarget(ScreenMode.FULLSCREEN), Presentation.HIDDEN),
        DisplayRule(RuleTarget(ScreenMode.BOTH), Presentation.LINE),
        DisplayRule(RuleTarget(ScreenMode.BOTH, "notifications", "chat"), Presentation.EXPANDED),
        DisplayRule(RuleTarget(ScreenMode.BOTH, "notifications", "chat", "game"), Presentation.NORMAL),
    )

    @Test fun sourceAndForegroundAreIndependentAndOrderDoesNotMatter() {
        val policy = IslandDisplayPolicy(rules.reversed())
        assertEquals(Presentation.EXPANDED, policy.resolve("notifications", "chat", "video", true, true))
        assertEquals(Presentation.NORMAL, policy.resolve("notifications", "chat", "game", true, true))
        assertEquals(Presentation.LINE, policy.resolve("media", "chat", "video", true, true))
        assertEquals(Presentation.LINE, policy.resolve("notifications", "video", "chat", true, true))
    }

    @Test fun missingContextAndMissingSourceNeverMatchAppExceptions() {
        val policy = IslandDisplayPolicy(rules)
        assertEquals(Presentation.NORMAL, policy.resolve("timer", null, null, false, false))
        assertEquals(Presentation.COMPACT, policy.resolve("timer", null, null, true, false))
        assertEquals(Presentation.HIDDEN, policy.resolve("timer", null, null, false, true))
        assertEquals(Presentation.LINE, policy.resolve("notifications", null, null, true, true))
    }

    @Test fun malformedAndDuplicateRulesDoNotBreakRestoration() {
        val saved = rules.joinToString("\n") { it.encode() }
        assertEquals(rules, DisplayRule.read("bad\n$saved\nUNKNOWN||||LINE\n$saved"))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read(null))
    }
}

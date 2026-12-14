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

    @Test fun iconPlacementFollowsTheSecondaryBubbleUnlessPinnedToTheIsland() {
        val legacy = DisplayRule.read("ALWAYS|notifications|||COMPACT|SHOW").single()
        assertEquals(true, legacy.presentation.useNotificationBubble(true))
        assertEquals(false, legacy.presentation.useNotificationBubble(false))
        val inline = legacy.copy(presentation = Presentation.COMPACT_INLINE)
        val restored = DisplayRule.read(inline.encode())
        assertEquals(listOf(inline), restored)
        val style = IslandDisplayPolicy(restored).resolve("notifications", "chat", null, false, false)
        assertEquals(Presentation.COMPACT_INLINE, style)
        assertEquals(false, style.useNotificationBubble(true))
        assertEquals(false, style.useNotificationBubble(false))
    }

    @Test fun ownerHiddenNotificationsAreDeferredButExplicitAndScreenHidingAreNot() {
        val defaults = IslandHiding(owner = true, fullscreen = true)
        val policy = IslandDisplayPolicy(emptyList())
        assertEquals(true, policy.defersOwnerNotification("chat", "chat", false, false, defaults))
        assertEquals(false, policy.defersOwnerNotification("chat", "other", false, false, defaults))
        assertEquals(false, policy.defersOwnerNotification("chat", "chat", false, true, defaults))
        val hidden = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "chat"), Presentation.HIDDEN)
        assertEquals(false, IslandDisplayPolicy(listOf(hidden)).defersOwnerNotification("chat", "chat", false, false, defaults))
        val expanded = hidden.copy(presentation = Presentation.EXPANDED, overrideHiding = true)
        assertEquals(false, IslandDisplayPolicy(listOf(expanded)).defersOwnerNotification("chat", "chat", false, false, defaults))
    }

    @Test fun pausedRulesRoundTripWithoutTakingEffect() {
        val old = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "chat"), Presentation.EXPANDED, true)
        val paused = old.copy(enabled = false)
        assertEquals(listOf(paused), DisplayRule.read(paused.encode()))
        val policy = IslandDisplayPolicy(listOf(paused))
        assertEquals(false, policy.canShowException(null, false, false))
        assertEquals(Presentation.NORMAL, policy.resolve("notifications", "chat", null, false, false))
        assertEquals(Presentation.EXPANDED, IslandDisplayPolicy(listOf(old)).resolve("notifications", "chat", null, false, false))
    }

    @Test fun exactScreenConditionsAreMoreSpecificWithoutChangingLegacyPriority() {
        val general = DisplayRule(RuleTarget(ScreenMode.PORTRAIT), Presentation.LINE)
        val fullscreen = DisplayRule(RuleTarget(ScreenMode.FULLSCREEN), Presentation.COMPACT)
        val exact = DisplayRule(RuleTarget(ScreenMode.FULL_PORTRAIT), Presentation.EXPANDED)
        val windowed = DisplayRule(RuleTarget(ScreenMode.WINDOWED_LANDSCAPE), Presentation.HIDDEN)
        val policy = IslandDisplayPolicy(listOf(general, fullscreen, exact, windowed))
        assertEquals(Presentation.LINE, policy.resolve("notifications", "chat", null, false, false))
        assertEquals(Presentation.EXPANDED, policy.resolve("notifications", "chat", null, false, true))
        assertEquals(Presentation.COMPACT, policy.resolve("notifications", "chat", null, true, true))
        assertEquals(Presentation.HIDDEN, policy.resolve("notifications", "chat", null, true, false))
        assertEquals(listOf(general, fullscreen, exact, windowed), DisplayRule.read(listOf(general, fullscreen, exact, windowed).joinToString("\n") { it.encode() }))
    }

    @Test fun hiddenAndOrdinaryRulesCannotKeepTheHostVisible() {
        val target = RuleTarget(ScreenMode.ALWAYS)
        val hidden = DisplayRule(target, Presentation.HIDDEN, overrideHiding = true)
        val ordinary = DisplayRule(target.copy(source = "mail"), Presentation.LINE)
        val policy = IslandDisplayPolicy(listOf(hidden, ordinary))
        assertEquals(false, policy.canShowException(null, true, true))
    }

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

    @Test fun existingRulesRespectHidingUntilExplicitlyOverridden() {
        val defaults = IslandHiding(landscape = true, fullscreen = true, owner = true)
        val old = DisplayRule.read("ALWAYS|notifications|chat||LINE").single()
        val exception = old.copy(overrideHiding = true)
        assertEquals(listOf(exception), DisplayRule.read(exception.encode()))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read(old.encode() + "|unknown"))
        for (landscape in listOf(false, true)) {
            for (fullscreen in listOf(false, true)) {
                val policy = IslandDisplayPolicy(listOf(exception))
                assertEquals(Presentation.HIDDEN, IslandDisplayPolicy(listOf(old)).resolve(
                    "notifications", "chat", "chat", landscape, fullscreen, defaults,
                ))
                assertEquals(Presentation.LINE, policy.resolve("notifications", "chat", "chat", landscape, fullscreen, defaults))
                val other = if (fullscreen || landscape) Presentation.HIDDEN else Presentation.NORMAL
                assertEquals(other, policy.resolve("notifications", "mail", "chat", landscape, fullscreen, defaults))
            }
        }
    }

    @Test fun onlyWinningRuleMayBypassHiding() {
        val fallback = DisplayRule(RuleTarget(ScreenMode.FULLSCREEN, foreground = "game"), Presentation.NORMAL, true)
        val specific = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "chat"), Presentation.EXPANDED)
        val policy = IslandDisplayPolicy(listOf(fallback, specific))
        val defaults = IslandHiding(fullscreen = true)
        assertEquals(listOf(specific, fallback), policy.ordered)
        assertEquals(false, policy.canShowException("game", true, false))
        assertEquals(false, policy.canShowException("other", false, true))
        assertEquals(true, policy.canShowException("game", false, true))
        assertEquals(Presentation.HIDDEN, policy.resolve("notifications", "chat", "game", false, true, defaults))
        assertEquals(Presentation.NORMAL, policy.resolve("notifications", "mail", "game", false, true, defaults))
    }

    @Test fun taskerProviderSkipsOnlyOwnerHiding() {
        val tasker = "pl.nes0x.taskerislandintergration"
        val defaults = IslandHiding(owner = true, fullscreen = true, landscape = true)
        val policy = IslandDisplayPolicy(emptyList())
        fun resolve(group: String, source: String) =
            policy.resolve(group, source, source, false, false, defaults)

        assertEquals(Presentation.NORMAL, resolve("remote_providers", tasker))
        assertEquals(Presentation.HIDDEN, resolve("notifications", tasker))
        assertEquals(Presentation.HIDDEN, resolve("remote_providers", "other.provider"))
        assertEquals(Presentation.HIDDEN, policy.resolve("remote_providers", tasker, tasker, false, true, defaults))
        assertEquals(Presentation.HIDDEN, policy.resolve("remote_providers", tasker, tasker, true, false, defaults))

        val target = RuleTarget(ScreenMode.ALWAYS, "remote_providers", tasker, tasker)
        for (style in listOf(Presentation.HIDDEN, Presentation.COMPACT)) {
            val custom = IslandDisplayPolicy(listOf(DisplayRule(target, style)))
            assertEquals(style, custom.resolve("remote_providers", tasker, tasker, false, false, defaults))
        }
    }

    @Test fun mediaAndNavigationHidingOnlyAffectTheirOwnItems() {
        val defaults = IslandHiding(mediaOwner = true, navigationOwner = true)
        val policy = IslandDisplayPolicy(emptyList())
        for (group in listOf("media", "navigation")) {
            assertEquals(Presentation.HIDDEN, policy.resolve(group, "maps", "maps", false, false, defaults))
            assertEquals(Presentation.NORMAL, policy.resolve(group, "maps", "chat", false, false, defaults))
            assertEquals(Presentation.NORMAL, policy.resolve(group, null, null, false, false, defaults))
        }
        assertEquals(Presentation.NORMAL, policy.resolve("notifications", "maps", "maps", false, false, defaults))
    }
}

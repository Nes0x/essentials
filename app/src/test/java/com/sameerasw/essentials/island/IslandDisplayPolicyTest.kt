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

    @Test fun manualVideoPanelIgnoresPreviewSuppressionButKeepsOwnerTextAndGroupingRules() {
        val video = "com.google.android.youtube"
        val target = RuleTarget(ScreenMode.ALWAYS, "notifications", "chat")
        val title = NotificationTextCondition(NotificationTextField.TITLE, NotificationTextMatch.EXACT, "Private")
        val body = NotificationTextCondition(NotificationTextField.BODY, NotificationTextMatch.CONTAINS, "invoice")
        val policy = IslandDisplayPolicy(listOf(
            DisplayRule(target, Presentation.COMPACT, grouping = NotificationGrouping.GROUP),
            DisplayRule(target.copy(notificationText = title), Presentation.HIDDEN),
            DisplayRule(target.copy(notificationText = body), Presentation.LINE, grouping = NotificationGrouping.SEPARATE),
            DisplayRule(target.copy(mode = ScreenMode.BOTH), Presentation.EXPANDED),
        ))
        val hiding = IslandHiding(landscape = true, fullscreen = true, owner = true)
        val message = NotificationContent("Mail", "INVOICE ready")
        for (landscape in listOf(false, true)) for (fullscreen in listOf(false, true)) {
            val panel = capturePanelVisibility(fullscreen) { content: NotificationContent, mode ->
                policy.manualNotification("chat", video, landscape, mode, hiding, content)
            }
            assertEquals(Presentation.LINE, panel(message))
            assertEquals(Presentation.HIDDEN, panel(NotificationContent("private", "unread")))
            assertEquals(Presentation.HIDDEN, policy.manualNotification(video, video, landscape, fullscreen, hiding, message))
            assertEquals(NotificationGrouping.SEPARATE, policy.notificationGrouping("chat", video, landscape, fullscreen, message))
            assertEquals(if (landscape || fullscreen) Presentation.HIDDEN else Presentation.LINE,
                policy.resolve("notifications", "chat", video, landscape, fullscreen, hiding, message))
        }
    }

    @Test fun transientBarDoesNotRegroupAnOpenList() {
        val content = NotificationContent("Chat", "Hi")
        val policy = IslandDisplayPolicy(listOf(
            DisplayRule(RuleTarget(ScreenMode.FULLSCREEN), Presentation.NORMAL, grouping = NotificationGrouping.GROUP),
            DisplayRule(RuleTarget(ScreenMode.WINDOWED), Presentation.NORMAL, grouping = NotificationGrouping.SEPARATE),
        ))
        var fullscreen = false
        val group = capturePanelVisibility(fullscreen) { source: String, mode ->
            policy.notificationGrouping(source, "video", true, mode, content)
        }
        fullscreen = true
        assertEquals(NotificationGrouping.GROUP, policy.notificationGrouping("chat", "video", true, fullscreen, content))
        assertEquals(NotificationGrouping.SEPARATE, group("chat"))
    }

    @Test fun groupingIsIndependentFromPresentationAndKeepsExistingRulesUnchanged() {
        val general = RuleTarget(ScreenMode.ALWAYS, group = "notifications", source = "chat")
        val specific = RuleTarget(
            ScreenMode.ALWAYS,
            source = "chat",
            notificationText = NotificationTextCondition(NotificationTextField.BODY, NotificationTextMatch.CONTAINS, "urgent"),
        )
        val defaults = DisplayRule(general, Presentation.LINE, grouping = NotificationGrouping.GROUP)
        val exception = DisplayRule(specific, Presentation.NORMAL, grouping = NotificationGrouping.SEPARATE)
        val moreSpecificStyle = DisplayRule(RuleTarget(ScreenMode.PORTRAIT, foreground = "other", source = "chat"), Presentation.EXPANDED)
        val policy = IslandDisplayPolicy(listOf(defaults, exception, moreSpecificStyle))
        val matching = NotificationContent("Message", "Urgent!")
        val other = NotificationContent("Urgent", "Message")
        assertEquals(Presentation.EXPANDED, policy.resolve("notifications", "chat", "other", false, false, notification = matching))
        assertEquals(NotificationGrouping.SEPARATE, policy.notificationGrouping("chat", "other", false, false, matching))
        assertEquals(NotificationGrouping.GROUP, policy.notificationGrouping("chat", "other", false, false, other))
        assertEquals(NotificationGrouping.DEFAULT, policy.notificationGrouping("mail", "other", false, false, matching))
        assertEquals(listOf(defaults, exception), DisplayRule.read(defaults.encode() + "\n" + exception.encode()))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read(defaults.encode() + "|SEPARATE_NOTIFICATIONS"))
        assertEquals(NotificationGrouping.DEFAULT, DisplayRule.read("ALWAYS|notifications|||LINE").single().grouping)
    }

    @Test fun literalTextRulesMatchOnlyNotificationsAndRespectSpecificity() {
        val target = RuleTarget(ScreenMode.ALWAYS, group = "notifications,media", source = "chat")
        val fallback = DisplayRule(target, Presentation.COMPACT)
        val query = NotificationTextCondition(NotificationTextField.TITLE_OR_BODY, NotificationTextMatch.CONTAINS, "Łódź [.]")
        val filter = DisplayRule(target.copy(notificationText = query), Presentation.LINE)
        val policy = IslandDisplayPolicy(listOf(fallback, filter))
        val content = NotificationContent("Inne", "Przejazd do ŁÓDŹ [.] dziś")
        assertEquals(Presentation.LINE, policy.resolve("notifications", "chat", null, false, false, notification = content))
        assertEquals(Presentation.COMPACT, policy.resolve("notifications", "chat", null, false, false,
            notification = NotificationContent("", "Łódź a")))
        assertEquals(Presentation.COMPACT, policy.resolve("notifications", "chat", null, false, false))
        assertEquals(Presentation.NORMAL, policy.resolve("notifications", "mail", null, false, false, notification = content))
        assertEquals(Presentation.COMPACT, policy.resolve("media", "chat", null, false, false, notification = content))
    }

    @Test fun exactAndTitleOnlyMatchWholeFieldAndDoNotDeferExplicitlyHiddenMessages() {
        val title = NotificationTextCondition(NotificationTextField.TITLE, NotificationTextMatch.EXACT, "Alarm")
        val rule = DisplayRule(RuleTarget(ScreenMode.ALWAYS, notificationText = title), Presentation.HIDDEN)
        val policy = IslandDisplayPolicy(listOf(rule))
        val hiding = IslandHiding(owner = true)
        val matching = NotificationContent(" alarm ", "")
        val other = NotificationContent("Alarm from app", "Alarm")
        assertEquals(Presentation.HIDDEN, policy.resolve("notifications", "chat", null, false, false, notification = matching))
        assertEquals(Presentation.NORMAL, policy.resolve("notifications", "chat", null, false, false, notification = other))
        assertEquals(false, policy.defersOwnerNotification("chat", "chat", false, false, hiding, matching))
        assertEquals(true, policy.defersOwnerNotification("chat", "chat", false, false, hiding, other))
        assertEquals(false, title.copy(field = NotificationTextField.BODY).matches(matching))
        assertEquals(true, title.copy(field = NotificationTextField.BODY).matches(other))
    }

    @Test fun textRuleStorageRoundTripsUnicodeSeparatorsAndNeverBroadensMalformedRules() {
        val query = NotificationTextCondition(NotificationTextField.BODY, NotificationTextMatch.CONTAINS, "Zażółć|gęślą\njaźń!")
        val rule = DisplayRule(RuleTarget(ScreenMode.ALWAYS, "notifications", notificationText = query), Presentation.HIDDEN)
        val encoded = rule.encode()
        assertEquals(1, encoded.lineSequence().count())
        assertEquals(listOf(rule), DisplayRule.read(encoded))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read(encoded + "|" + query.encode()))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read(encoded.replace("notifications", "media")))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read("ALWAYS|notifications|||LINE|TEXT:TITLE:EXACT:"))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read("ALWAYS|notifications|||LINE|TEXT:TITLE:EXACT:_w"))
    }

    @Test fun editingTargetsRefreshesAllMatchesWithoutChangingTheOriginal() {
        val original = RuleTarget(ScreenMode.ALWAYS, "media", "old", "reader")
        val edited = original.copy(group = "notifications,timer", source = "chat,mail", foreground = "game,video")
        val rule = DisplayRule(edited, Presentation.LINE, setOf(VisibilityException.FULLSCREEN))
        val policy = IslandDisplayPolicy(listOf(rule, DisplayRule(original, Presentation.COMPACT)))
        val hiding = IslandHiding(fullscreen = true)
        assertEquals(Presentation.LINE, policy.resolve("timer", "mail", "video", false, true, hiding))
        assertEquals(Presentation.NORMAL, policy.resolve("timer", "mailbox", "video", false, false))
        assertEquals(Presentation.COMPACT, policy.resolve("media", "old", "reader", false, false))
        val paused = IslandDisplayPolicy(listOf(rule.copy(enabled = false)))
        assertEquals(false, paused.canShowException("video", false, true, hiding))
        assertEquals(Presentation.HIDDEN, paused.resolve("timer", "mail", "video", false, true, hiding))
    }

    @Test fun multipleSelectionsMatchAnyValueWithinEachFieldAndAllFieldsTogether() {
        val target = RuleTarget(
            ScreenMode.PORTRAIT,
            group = setOf("notifications", "media").encodeRuleValues(),
            source = setOf("chat", "mail").encodeRuleValues(),
            foreground = setOf("game", "video").encodeRuleValues(),
        ).withScreenModes(setOf(ScreenMode.PORTRAIT, ScreenMode.BOTH))
        val rule = DisplayRule(target, Presentation.COMPACT_INLINE, setOf(VisibilityException.OWNER))
        assertEquals(listOf(rule), DisplayRule.read(rule.encode()))
        val policy = IslandDisplayPolicy(listOf(rule))
        for (group in listOf("notifications", "media", "timer")) {
            for (source in listOf("chat", "mail", "other", null)) {
                for (foreground in listOf("game", "video", "other", null)) {
                    for (landscape in listOf(false, true)) {
                        for (fullscreen in listOf(false, true)) {
                            val matches = group in listOf("notifications", "media") &&
                                source in listOf("chat", "mail") && foreground in listOf("game", "video") &&
                                (!landscape || fullscreen)
                            assertEquals(
                                if (matches) Presentation.COMPACT_INLINE else Presentation.NORMAL,
                                policy.resolve(group, source, foreground, landscape, fullscreen),
                            )
                        }
                    }
                }
            }
        }
        assertEquals(listOf(rule.copy(enabled = false)), DisplayRule.read(rule.copy(enabled = false).encode()))
    }

    @Test fun priorityUsesOnlyTheMatchingScreenAlternativeAndStableSavedOrder() {
        val multi = DisplayRule(
            RuleTarget(ScreenMode.PORTRAIT, source = "chat,mail").withScreenModes(setOf(ScreenMode.PORTRAIT, ScreenMode.BOTH)),
            Presentation.LINE,
        )
        val full = DisplayRule(RuleTarget(ScreenMode.FULLSCREEN, source = "chat"), Presentation.EXPANDED)
        val policy = IslandDisplayPolicy(listOf(multi, full))
        assertEquals(Presentation.EXPANDED, policy.resolve("notifications", "chat", null, false, true))
        assertEquals(Presentation.LINE, policy.resolve("notifications", "chat", null, true, true))
        val first = DisplayRule(RuleTarget(ScreenMode.PORTRAIT, source = "chat"), Presentation.HIDDEN)
        assertEquals(Presentation.HIDDEN, IslandDisplayPolicy(listOf(first, multi)).resolve("notifications", "chat", null, false, false))
    }

    @Test fun groupedRulesRoundTripCanonicalSelectionsAndRejectMalformedWildcards() {
        val raw = "BOTH,PORTRAIT|notifications,media|mail,chat|video,game|LINE|SHOW_OWNER|OFF"
        val rule = DisplayRule.read(raw).single()
        assertEquals("PORTRAIT,BOTH|media,notifications|chat,mail|game,video|LINE|SHOW_OWNER|OFF", rule.encode())
        assertEquals(listOf(rule), DisplayRule.read(raw + "\n" + rule.encode()))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read("ALWAYS,PORTRAIT||||LINE"))
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read("ALWAYS||chat,||LINE"))
        assertEquals("ALWAYS||||LINE", DisplayRule(RuleTarget(ScreenMode.ALWAYS).withScreenModes(emptySet()), Presentation.LINE).encode())
    }

    @Test fun multiForegroundExceptionsKeepHostOnlyForMatchingAppsAndScreens() {
        val rule = DisplayRule(
            RuleTarget(ScreenMode.ALWAYS, foreground = "game,video").withScreenModes(setOf(ScreenMode.LANDSCAPE, ScreenMode.FULL_PORTRAIT)),
            Presentation.EXPANDED, setOf(VisibilityException.LANDSCAPE, VisibilityException.FULLSCREEN),
        )
        val hiding = IslandHiding(landscape = true, fullscreen = true)
        val policy = IslandDisplayPolicy(listOf(rule))
        assertEquals(true, policy.canShowException("video", true, false, hiding))
        assertEquals(true, policy.canShowException("game", false, true, hiding))
        assertEquals(false, policy.canShowException("other", true, false, hiding))
        assertEquals(false, policy.canShowException(null, false, true, hiding))
        assertEquals(Presentation.HIDDEN, policy.resolve("notifications", "chat", "other", true, false, hiding))
        assertEquals(Presentation.EXPANDED, policy.resolve("notifications", "chat", "video", true, false, hiding))
    }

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
        val expanded = hidden.copy(presentation = Presentation.EXPANDED, exceptions = allVisibilityExceptions)
        assertEquals(false, IslandDisplayPolicy(listOf(expanded)).defersOwnerNotification("chat", "chat", false, false, defaults))
    }

    @Test fun pausedRulesRoundTripWithoutTakingEffect() {
        val old = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "chat"), Presentation.EXPANDED, allVisibilityExceptions)
        val paused = old.copy(enabled = false)
        assertEquals(listOf(paused), DisplayRule.read(paused.encode()))
        val policy = IslandDisplayPolicy(listOf(paused))
        assertEquals(false, policy.canShowException(null, false, false, IslandHiding()))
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

    @Test fun everyExceptionCombinationRoundTripsAndOnlyBypassesSelectedRestrictions() {
        val restrictions = VisibilityException.entries
        val defaults = IslandHiding(landscape = true, fullscreen = true, owner = true)
        for (mask in 0 until (1 shl restrictions.size)) {
            val exceptions = restrictions.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.toSet()
            val rule = DisplayRule(RuleTarget(ScreenMode.ALWAYS), Presentation.EXPANDED, exceptions)
            assertEquals(listOf(rule), DisplayRule.read(rule.encode()))
            assertEquals(listOf(rule.copy(enabled = false)), DisplayRule.read(rule.copy(enabled = false).encode()))
            val policy = IslandDisplayPolicy(listOf(rule))
            for (landscape in listOf(false, true)) {
                for (fullscreen in listOf(false, true)) {
                    for (sameApp in listOf(false, true)) {
                        val expected = if (
                            landscape && VisibilityException.LANDSCAPE !in exceptions ||
                            fullscreen && VisibilityException.FULLSCREEN !in exceptions ||
                            sameApp && VisibilityException.OWNER !in exceptions
                        ) Presentation.HIDDEN else Presentation.EXPANDED
                        assertEquals(expected, policy.resolve("notifications", "chat", if (sameApp) "chat" else "other", landscape, fullscreen, defaults))
                    }
                }
            }
        }
        val legacy = DisplayRule.read("ALWAYS|notifications|chat||LINE|SHOW|OFF").single()
        assertEquals(allVisibilityExceptions, legacy.exceptions)
        assertEquals(false, legacy.enabled)
        assertEquals("ALWAYS|notifications|chat||LINE|SHOW|OFF", legacy.encode())
        assertEquals(emptyList<DisplayRule>(), DisplayRule.read("ALWAYS||||LINE|SHOW_OWNER|UNKNOWN"))
    }

    @Test fun hostNeedsOneRuleCoveringAllActiveScreenRestrictions() {
        val defaults = IslandHiding(landscape = true, fullscreen = true)
        val land = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "chat"), Presentation.LINE, setOf(VisibilityException.LANDSCAPE))
        val full = land.copy(target = land.target.copy(source = "mail"), exceptions = setOf(VisibilityException.FULLSCREEN))
        val owner = land.copy(exceptions = setOf(VisibilityException.OWNER))
        assertEquals(true, IslandDisplayPolicy(listOf(land)).canShowException(null, true, false, defaults))
        assertEquals(false, IslandDisplayPolicy(listOf(land)).canShowException(null, true, true, defaults))
        assertEquals(false, IslandDisplayPolicy(listOf(land, full)).canShowException(null, true, true, defaults))
        assertEquals(false, IslandDisplayPolicy(listOf(owner)).canShowException(null, false, true, defaults))
        assertEquals(true, IslandDisplayPolicy(listOf(land.copy(exceptions = land.exceptions + full.exceptions))).canShowException(null, true, true, defaults))
        assertEquals(true, IslandDisplayPolicy(listOf(land)).canShowException(null, true, true, defaults.copy(fullscreen = false)))
    }

    @Test fun sourceExceptionAlsoAppliesToMediaAndNavigationButNotScreenHiding() {
        val rule = DisplayRule(RuleTarget(ScreenMode.ALWAYS), Presentation.LINE, setOf(VisibilityException.OWNER))
        val policy = IslandDisplayPolicy(listOf(rule))
        val defaults = IslandHiding(mediaOwner = true, navigationOwner = true, fullscreen = true)
        for (group in listOf("media", "navigation")) {
            assertEquals(Presentation.LINE, policy.resolve(group, "app", "app", false, false, defaults))
            assertEquals(Presentation.HIDDEN, policy.resolve(group, "app", "app", false, true, defaults))
        }
    }

    @Test fun selectiveExceptionsPreserveDeferredNotificationBehavior() {
        val defaults = IslandHiding(owner = true, fullscreen = true)
        val rule = DisplayRule(RuleTarget(ScreenMode.ALWAYS), Presentation.EXPANDED, setOf(VisibilityException.FULLSCREEN))
        val policy = IslandDisplayPolicy(listOf(rule))
        assertEquals(true, policy.defersOwnerNotification("chat", "chat", false, true, defaults))
        assertEquals(false, IslandDisplayPolicy(listOf(rule.copy(exceptions = allVisibilityExceptions))).defersOwnerNotification("chat", "chat", false, true, defaults))
        assertEquals(false, IslandDisplayPolicy(emptyList()).defersOwnerNotification("chat", "chat", false, true, defaults))
    }

    @Test fun hiddenAndOrdinaryRulesCannotKeepTheHostVisible() {
        val target = RuleTarget(ScreenMode.ALWAYS)
        val hidden = DisplayRule(target, Presentation.HIDDEN, exceptions = allVisibilityExceptions)
        val ordinary = DisplayRule(target.copy(source = "mail"), Presentation.LINE)
        val policy = IslandDisplayPolicy(listOf(hidden, ordinary))
        assertEquals(false, policy.canShowException(null, true, true, IslandHiding(landscape = true, fullscreen = true)))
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
        val exception = old.copy(exceptions = allVisibilityExceptions)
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
        val fallback = DisplayRule(RuleTarget(ScreenMode.FULLSCREEN, foreground = "game"), Presentation.NORMAL, allVisibilityExceptions)
        val specific = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "chat"), Presentation.EXPANDED)
        val policy = IslandDisplayPolicy(listOf(fallback, specific))
        val defaults = IslandHiding(fullscreen = true)
        assertEquals(listOf(specific, fallback), policy.ordered)
        assertEquals(false, policy.canShowException("game", true, false, defaults))
        assertEquals(false, policy.canShowException("other", false, true, defaults))
        assertEquals(true, policy.canShowException("game", false, true, defaults))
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

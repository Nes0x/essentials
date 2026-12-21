package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.IslandDisplayPolicy
import com.sameerasw.essentials.island.model.IslandHiding
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.InteractionOverrides
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.QueueInfo
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.state.Cancellable
import com.sameerasw.essentials.island.state.DelayScheduler
import com.sameerasw.essentials.island.state.IslandController
import com.sameerasw.essentials.island.plugins.media.musicLineInteractions
import com.sameerasw.essentials.island.plugins.notifications.NotificationsPlugin
import com.sameerasw.essentials.island.plugins.notifications.PopupCountdown
import com.sameerasw.essentials.island.plugins.notifications.hideInFullscreen
import com.sameerasw.essentials.island.plugins.notifications.popupDuration
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.PluginRequest

class IslandControllerTest {
    private class FakeScheduler : DelayScheduler {
        val pending = mutableListOf<() -> Unit>()
        override fun schedule(delayMs: Long, action: () -> Unit): Cancellable {
            pending += action
            return Cancellable { pending.remove(action) }
        }
        fun runAll() = pending.toList().forEach { it() }.also { pending.clear() }
    }

    private val scheduler = FakeScheduler()
    private val controller = IslandController(scheduler)

    private fun item(
        key: String,
        priority: Int = 30,
        dismissed: () -> Unit = {},
        timeoutMs: Long? = null,
        timedOut: (() -> Unit)? = null,
        sourcePackage: String? = null,
        contentId: String? = null,
        interactions: InteractionOverrides = InteractionOverrides.Default,
    ) = IslandItem(
        key = key,
        priority = priority,
        sourcePackage = sourcePackage,
        contentId = contentId,
        placement = CompactPlacement.Dynamic,
        compact = listOf(CompactCell("$key.icon") {}),
        line = LineContent(icon = {}, start = "a", end = "b"),
        expanded = ExpandedContent { },
        interactions = interactions,
        dismissible = true,
        onDismiss = dismissed,
        expandedTimeoutMs = timeoutMs,
        onExpandedTimeout = timedOut,
    )

    private fun IslandItem.withInlinePeek() = asInlinePeek(compact)

    private val stage get() = controller.state.value.stage

    @Test fun briefOnlyNotificationRequiresManualExpansion() {
        val manual = mutableListOf<String>()
        controller.onManualExpand = { manual += it }
        controller.setBriefOnlySources(setOf("notifications"))
        controller.setItems("notifications", listOf(item("chat")))
        controller.handle(PluginRequest.Expand("chat"))
        assertEquals(IslandStage.Hidden, stage)
        assertTrue(controller.canExpand("chat"))
        controller.handle(PluginRequest.Expand("chat", manual = true))
        assertEquals(IslandStage.Expanded, stage)
        assertEquals(listOf("chat"), manual)
    }

    @Test fun mediaJoiningAndLeavingDoesNotReplaceNotificationBubble() {
        fun bubble(key: String, priority: Int) = IslandItem(
            key = key,
            priority = priority,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("$key.icon") {}),
            compactVisible = false,
            sideBubble = SideBubble(priority, {}, listOf(StackIcon(key) {})),
        )
        controller.setItems("notifications", listOf(bubble("chat", SideBubblePriority.NOTIFICATION)))
        assertEquals("chat", controller.state.value.sideBubbleKey)
        controller.setItems("media", listOf(bubble("player", SideBubblePriority.MEDIA)))
        assertEquals("chat", controller.state.value.sideBubbleKey)
        assertEquals(listOf("player", "chat"), controller.state.value.sideBubble?.icons?.map { it.key })
        controller.splitBubbles = true
        controller.refreshPresentation()
        assertEquals("chat", controller.state.value.sideBubbleKey)
        assertEquals(listOf("chat"), controller.state.value.sideBubble?.icons?.map { it.key })
        assertEquals(listOf("player"), controller.state.value.splitBubble?.icons?.map { it.key })
        controller.setItems("notifications", emptyList())
        assertNull(controller.state.value.sideBubble)
        assertEquals(listOf("player"), controller.state.value.splitBubble?.icons?.map { it.key })
        assertEquals(IslandStage.Compact, stage)
        controller.setItems("notifications", listOf(bubble("chat", SideBubblePriority.NOTIFICATION)))
        controller.setItems("media", emptyList())
        assertEquals("chat", controller.state.value.sideBubbleKey)
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun mergedBubbleKeepsPanelGestureSeparateFromTapAndMedia() {
        var taps = 0
        var holds = 0
        fun bubble(key: String, priority: Int, icon: StackIcon) = IslandItem(
            key = key,
            priority = priority,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("$key.icon") {}),
            compactVisible = false,
            sideBubble = SideBubble(priority, {}, listOf(icon)),
        )
        val chat = StackIcon("chat", onSelect = { taps++ }, onLongPress = { holds++ }) {}
        controller.setItems("notifications", listOf(bubble("chat", SideBubblePriority.NOTIFICATION, chat)))
        controller.setItems("media", listOf(bubble("player", SideBubblePriority.MEDIA, StackIcon("player") {})))
        val icons = requireNotNull(controller.state.value.sideBubble).icons
        assertNull(icons.first().onLongPress)
        icons.last().onLongPress?.invoke()
        assertEquals(1, holds)
        assertEquals(0, taps)
        icons.last().onSelect?.invoke()
        assertEquals(1, taps)
    }

    @Test fun compactRuleOnlyBlocksAutomaticRequests() {
        controller.presentation = { _, _ -> Presentation.COMPACT }
        controller.setItems("timer", listOf(item("timer")))
        controller.handle(PluginRequest.Expand("timer"))
        assertEquals(IslandStage.Compact, stage)
        controller.handle(PluginRequest.Expand("timer", manual = true))
        assertEquals(IslandStage.Expanded, stage)
    }

    @Test fun queuedIconsOnlyNotificationDoesNotInheritAutomaticCard() {
        val key = NotificationsPlugin.ITEM_KEY
        controller.setItems("notifications", listOf(item(key, contentId = "a")))
        controller.handle(PluginRequest.Expand(key))
        assertEquals(IslandStage.Expanded, stage)
        controller.replacementPopup = { _, next ->
            assertEquals("b", next.contentId)
            PluginRequest.Collapse(key)
        }
        val published = mutableListOf<IslandStage>()
        controller.onStateChanged = { published.add(it.stage) }
        controller.setItems("notifications", listOf(item(key, contentId = "b")))
        assertEquals(listOf(IslandStage.Compact), published)
        assertNull(controller.state.value.focusedKey)
    }

    @Test fun queuedLinePreviewReplacesAutomaticCardWithoutPublishingAnotherExpandedCard() {
        val key = NotificationsPlugin.ITEM_KEY
        controller.setItems("notifications", listOf(item(key, contentId = "a")))
        controller.handle(PluginRequest.Expand(key))
        assertEquals(IslandStage.Expanded, stage)
        controller.replacementPopup = { _, _ -> PluginRequest.Peek(key, 1_000L) }
        val published = mutableListOf<IslandStage>()
        controller.onStateChanged = { published.add(it.stage) }
        controller.setItems("notifications", listOf(item(key, contentId = "b")))
        assertEquals(listOf(IslandStage.Line), published)
        assertEquals("b", controller.state.value.focused?.contentId)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun manualCardAndQuietUpdateDoNotUseAutomaticReplacementPolicy() {
        val key = NotificationsPlugin.ITEM_KEY
        controller.replacementPopup = { _, _ -> error("Not an automatic replacement") }
        controller.setItems("notifications", listOf(item(key, contentId = "a")))
        controller.handle(PluginRequest.Expand(key))
        controller.setItems("notifications", listOf(item(key, contentId = "a")))
        assertEquals(IslandStage.Expanded, stage)
        controller.handle(PluginRequest.Expand(key, manual = true))
        controller.setItems("notifications", listOf(item(key, contentId = "b")))
        assertEquals(IslandStage.Expanded, stage)
        assertEquals("b", controller.state.value.focused?.contentId)
    }

    @Test fun automaticReplacementStillAllowsAnotherExpandedNotification() {
        val key = NotificationsPlugin.ITEM_KEY
        controller.replacementPopup = { _, _ -> PluginRequest.Expand(key) }
        controller.setItems("notifications", listOf(item(key, contentId = "a")))
        controller.handle(PluginRequest.Expand(key))
        controller.setItems("notifications", listOf(item(key, contentId = "b")))
        assertEquals(IslandStage.Expanded, stage)
        assertEquals("b", controller.state.value.focused?.contentId)
    }

    @Test fun appSpecificRuleCanPromotePeekAndHideOnContextChange() {
        controller.presentation = { _, item ->
            if (item.sourcePackage == "chat") Presentation.EXPANDED else Presentation.COMPACT
        }
        controller.setItems("notifications", listOf(item("message", sourcePackage = "chat")))
        controller.handle(PluginRequest.Peek("message", 500L))
        assertEquals(IslandStage.Expanded, stage)
        controller.presentation = { _, _ -> Presentation.HIDDEN }
        controller.refreshPresentation()
        assertEquals(IslandStage.Hidden, stage)
        controller.presentation = { _, _ -> Presentation.NORMAL }
        controller.refreshPresentation()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun oneLineRuleOverridesGlobalLineSetting() {
        controller.presentation = { _, _ -> Presentation.LINE }
        controller.lineStageEnabled = false
        controller.setItems("timer", listOf(item("timer")))
        controller.handle(PluginRequest.Expand("timer"))
        assertEquals(IslandStage.Line, stage)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun messageCanExpandOverAnotherAppButStaysHiddenInItsOwner() {
        val message = item("notification", sourcePackage = "com.facebook.orca")
        var foreground = "com.facebook.orca"
        val policy = IslandDisplayPolicy(emptyList())
        controller.presentation = { group, entry ->
            policy.resolve(group, entry.sourcePackage, foreground, false, false, IslandHiding(owner = true))
        }
        controller.setItems("notifications", listOf(message))
        controller.expand(message.key)
        assertEquals(IslandStage.Hidden, stage)

        foreground = "com.twitter.android"
        controller.refreshPresentation()
        controller.expand(message.key)
        assertEquals(IslandStage.Expanded, stage)
        assertEquals(message.key, controller.state.value.focusedKey)
    }

    @Test fun hiddenWithoutItems() = assertEquals(IslandStage.Hidden, stage)

    @Test fun tapTogglesCompactAndExpanded() {
        controller.setItems("media", listOf(item("media")))
        assertEquals(IslandStage.Compact, stage)
        controller.onTap("media")
        assertEquals(IslandStage.Expanded, stage)
        controller.onTap(null)
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun peekReturnsToCompact() {
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        assertEquals(IslandStage.Line, stage)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun inlinePeekTakesOverCompactAndGivesItBack() {
        controller.setItems("media", listOf(item("media")))
        controller.setItems("sound", listOf(item("sound", 40).withInlinePeek()))
        controller.peek("sound", 3000)
        assertEquals(IslandStage.Compact, stage)
        assertEquals(setOf("sound"), controller.state.value.arrangement.visibleItems)
        scheduler.runAll()
        assertEquals(setOf("media", "sound"), controller.state.value.arrangement.visibleItems)
    }

    @Test fun disabledInlinePeekUsesTheLinePeek() {
        controller.inlinePeekEnabled = false
        val alert = IslandItem(
            key = "sound",
            priority = 40,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("sound.icon") {}),
            line = LineContent(icon = {}, start = "Sound", end = "Vibrate"),
            inlinePeek = true,
        )
        controller.setItems("sound", listOf(alert))
        controller.peek("sound", 1000)
        assertEquals(IslandStage.Line, controller.state.value.stage)
    }

    @Test fun inlinePeekWithAnEndSlotStaysWithinTheCellLimit() {
        val alert = IslandItem(
            key = "battery",
            priority = 40,
            placement = CompactPlacement.Pinned,
            compact = listOf(CompactCell("battery") {}),
            line = LineContent(icon = {}, start = "80%", end = "Charging", endSlot = {}),
            inlinePeek = true,
        )
        controller.setItems("battery", listOf(alert))
        controller.peek("battery", 3000)
        assertEquals(2, controller.state.value.items.getValue("battery").compact.size)
    }

    @Test fun inlinePeekShrinksTheSideBubbleToOneIconWhenOutOfRoom() {
        controller.compactFits = { _, _, leftHub, rightHub, _ -> if (leftHub + rightHub > 0f) null else 0 }
        val icons = listOf(StackIcon("first") { }, StackIcon("second") { })
        val notifications = IslandItem(
            key = "notifications",
            priority = 10,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("notifications.icon") {}),
            compactVisible = false,
            sideBubble = SideBubble(priority = SideBubblePriority.NOTIFICATION, onOpen = {}, icons = icons),
        )
        controller.secondaryBubbleEnabled = true
        controller.setItems("notifications", listOf(notifications))
        controller.setItems("sound", listOf(item("sound", 40).withInlinePeek()))
        val before = controller.state.value.sideBubble?.icons?.size
        controller.peek("sound", 3000)
        assertEquals(1, controller.state.value.sideBubble?.icons?.size)
        scheduler.runAll()
        assertEquals(before, controller.state.value.sideBubble?.icons?.size)
    }

    @Test fun inlinePeekKeepsItsRelatedChipOutOfTheBubbleUntilItEnds() {
        controller.secondaryBubbleEnabled = true
        controller.setBubbledSources(setOf("devices"))
        controller.setItems("devices", listOf(item("devices.battery"), item("devices", 40).withInlinePeek()))
        controller.peek("devices", 3000)
        assertNull(controller.state.value.sideBubble)
        scheduler.runAll()
        assertEquals(2, controller.state.value.sideBubble?.icons?.size)
    }

    @Test fun inlinePeekLeavesTheSideBubbleAloneWhenThereIsRoom() {
        val icons = listOf(StackIcon("first") { }, StackIcon("second") { })
        val notifications = IslandItem(
            key = "notifications",
            priority = 10,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("notifications.icon") {}),
            compactVisible = false,
            sideBubble = SideBubble(priority = SideBubblePriority.NOTIFICATION, onOpen = {}, icons = icons),
        )
        controller.compactFits = { _, _, _, _, _ -> 0 }
        controller.setItems("notifications", listOf(notifications))
        controller.setItems("sound", listOf(item("sound", 40).withInlinePeek()))
        controller.peek("sound", 3000)
        assertEquals(2, controller.state.value.sideBubble?.icons?.size)
    }

    @Test fun tapInLineExpands() {
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        controller.onTap(null)
        assertEquals(IslandStage.Expanded, stage)
        assertEquals("media", controller.state.value.focusedKey)
    }

    @Test fun consumedMediaLineTapDoesNotExpandOrChangeCompactTap() {
        var next = 0
        controller.setItems("media", listOf(item("media", interactions = InteractionOverrides(onLineTap = { next++; true }))))
        controller.peek("media", 3000)
        controller.onTap(null)
        assertEquals(1, next)
        assertEquals(IslandStage.Line, stage)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
        controller.onTap("media")
        assertEquals(IslandStage.Expanded, stage)
        assertEquals(1, next)
    }

    @Test fun disabledMusicLineIgnoresTapsUntilCapabilitiesChange() {
        var skips = 0
        var supported = true
        fun media(enabled: Boolean) = item("media", interactions = musicLineInteractions(
            enabled, next = { skips++ }, stillSupported = { supported },
        ))
        controller.setItems("media", listOf(media(false)))
        controller.peek("media", 3000)
        assertFalse(controller.onTap(null))
        assertEquals(0, skips)
        assertEquals(IslandStage.Line, stage)
        controller.setItems("media", listOf(media(true)))
        assertTrue(controller.onTap(null))
        assertEquals(1, skips)
        supported = false
        controller.onTap(null)
        assertEquals(1, skips)
        assertEquals(IslandStage.Line, stage)
    }

    @Test fun unhandledNonMediaLineTapStillExpands() {
        controller.setItems("timer", listOf(item("timer", interactions = InteractionOverrides(onLineTap = { false }))))
        controller.peek("timer", 3000)
        controller.onTap(null)
        assertEquals(IslandStage.Expanded, stage)
    }

    @Test fun peekNeverInterruptsExpanded() {
        controller.setItems("media", listOf(item("media")))
        controller.setItems("notif", listOf(item("notif", 10)))
        controller.expand("media")
        controller.peek("notif", 3000)
        assertEquals(IslandStage.Expanded, stage)
        assertEquals("media", controller.state.value.focusedKey)
    }

    @Test fun expandingTheFocusedNotificationRestartsItsTimer() {
        controller.expandedTimeoutMs = 5_000
        controller.setItems("notif", listOf(item("notif")))
        controller.expand("notif")
        val originalTimeout = scheduler.pending.single()

        controller.expand("notif")

        assertEquals(IslandStage.Expanded, stage)
        assertEquals("notif", controller.state.value.focusedKey)
        assertNotSame(originalTimeout, scheduler.pending.single())
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun oldCollapseAnimationCannotCloseNewlyExpandedNotification() {
        val commits = mutableListOf<() -> Unit>()
        controller.collapseAnimator = { commits += it }
        controller.setItems("notif", listOf(item("notif")))
        controller.expand("notif")
        controller.collapse()

        controller.expand("notif")
        commits.single().invoke()

        assertEquals(IslandStage.Expanded, stage)
        assertEquals("notif", controller.state.value.focusedKey)
        controller.collapse()
        commits.last().invoke()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun focusedItemRemovedFallsBack() {
        controller.setItems("media", listOf(item("media")))
        controller.setItems("notif", listOf(item("notif", 10)))
        controller.expand("notif")
        controller.setItems("notif", emptyList())
        assertEquals(IslandStage.Compact, stage)
        assertNull(controller.state.value.focusedKey)
    }

    @Test fun lineDisabledSkipsPeek() {
        controller.lineStageEnabled = false
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun dismissInvokesPlugin() {
        var dismissed = false
        controller.setItems("notif", listOf(item("notif", dismissed = { dismissed = true })))
        controller.expand("notif")
        controller.dismissFocused()
        assertEquals(true, dismissed)
    }

    @Test fun suppressionHides() {
        controller.setItems("media", listOf(item("media")))
        controller.setSuppressed(true)
        assertEquals(IslandStage.Hidden, stage)
    }

    @Test fun interactionRestartsPeekTimer() {
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        controller.onUserInteraction()
        assertEquals(1, scheduler.pending.size)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun interactionRestartsExpandedTimer() {
        controller.expandedTimeoutMs = 5000
        controller.setItems("media", listOf(item("media")))
        controller.expand("media")
        controller.onUserInteraction()
        assertEquals(1, scheduler.pending.size)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun itemExpandedTimeoutOverridesGlobalAndRunsItsAction() {
        var timedOut = false
        controller.expandedTimeoutMs = 0L
        controller.setItems("provider", listOf(item("provider", timeoutMs = 5_000L, timedOut = { timedOut = true })))
        controller.expand("provider")

        assertEquals(1, scheduler.pending.size)
        scheduler.runAll()

        assertTrue(timedOut)
        assertEquals(IslandStage.Expanded, stage)
    }

    @Test fun itemCanDisableGlobalExpandedTimeout() {
        controller.expandedTimeoutMs = 5_000L
        controller.setItems("provider", listOf(item("provider", timeoutMs = 0L)))
        controller.expand("provider")

        assertTrue(scheduler.pending.isEmpty())
        assertEquals(IslandStage.Expanded, stage)
    }

    @Test fun itemTimeoutActionCanUseGlobalExpandedTimeout() {
        var timedOut = false
        controller.expandedTimeoutMs = 5_000L
        controller.setItems("provider", listOf(item("provider", timedOut = { timedOut = true })))
        controller.expand("provider")

        scheduler.runAll()

        assertTrue(timedOut)
        assertEquals(IslandStage.Expanded, stage)
    }

    @Test fun collapseWaitsForAnimator() {
        var pendingCommit: (() -> Unit)? = null
        controller.collapseAnimator = { pendingCommit = it }
        controller.setItems("media", listOf(item("media")))
        controller.expand("media")
        controller.collapse()
        assertEquals(IslandStage.Expanded, stage)
        pendingCommit!!.invoke()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun queuedDismissKeepsExpanded() {
        var dismissed = false
        val next = item("notif")
        val current = IslandItem(
            key = "notif",
            priority = 10,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("notif.icon") {}),
            expanded = ExpandedContent { },
            dismissible = true,
            onDismiss = { dismissed = true },
            queue = QueueInfo(next = next, onAdvance = {}),
        )
        controller.setItems("notif", listOf(current))
        controller.expand("notif")
        controller.dismissFocused()
        assertEquals(true, dismissed)
        assertEquals(IslandStage.Expanded, stage)
    }

    @Test fun fullscreenSettingRestoredAtTenSecondsWaitsForRelease() {
        val timer = PopupCountdown()
        assertEquals(12_000L, timer.start(0, 12_000))
        assertFalse(hideInFullscreen(true, true, timer.held))
        timer.pause(8_000)
        // The external automation restores hiding while the finger stays down.
        assertFalse(hideInFullscreen(true, false, timer.held))
        timer.pause(10_000)
        assertEquals(4_000L, timer.resume(30_000))
        assertTrue(hideInFullscreen(true, false, timer.held))
        assertFalse(hideInFullscreen(false, false, timer.held))
        assertNull(timer.resume(31_000))
    }

    @Test fun pausedConversationResetsOnlyForFreshMessages() {
        val timer = PopupCountdown()
        timer.start(0, 4500)
        timer.pause(3500)
        assertNull(timer.start(5000, 8500))
        assertEquals(8500L, timer.resume(15000))
        timer.pause(16000)
        assertEquals(7500L, timer.resume(20000))
    }

    @Test fun cancellingHeldAlertDoesNotRearmItsTimer() {
        val timer = PopupCountdown()
        timer.start(0, 3000)
        timer.pause(500)
        timer.cancel()
        assertNull(timer.resume(12000))
        assertFalse(timer.held)
        assertEquals(5000L, timer.start(15000, 5000))
    }

    @Test fun appDurationOverridesDefaultButNotOneTimeCodes() {
        assertEquals(4500L, popupDuration(4500, null, null))
        assertEquals(4500L, popupDuration(4500, -1, null))
        assertEquals(4500L, popupDuration(4500, 60001, null))
        assertEquals(12000L, popupDuration(4500, 12000, null))
        assertEquals(60000L, popupDuration(4500, 12000, 60000))
    }

    @Test fun quickReplyBlocksExpandedTimeoutEvenAfterFingerLifts() {
        val notifications = NotificationsPlugin()
        val key = NotificationsPlugin.ITEM_KEY
        controller.expandedTimeoutMs = 1000
        controller.managesOwnTimeout = { it == key && notifications.ownsExpandedTimeout }
        controller.setItems(key, listOf(item(key)))
        controller.expand(key)
        assertEquals(1, scheduler.pending.size)

        notifications.setReplyActive(true)
        controller.onUserInteraction()
        assertTrue(scheduler.pending.isEmpty())
        controller.setUserHold(true)
        controller.setUserHold(false)
        scheduler.runAll()
        assertEquals(IslandStage.Expanded, stage)

        notifications.setReplyActive(false)
        controller.onUserInteraction()
        assertEquals(1, scheduler.pending.size)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun globalTimeoutCannotShortenManagedNotification() {
        controller.expandedTimeoutMs = 1000
        controller.managesOwnTimeout = { it == "notifications" }
        controller.setItems("notifications", listOf(item("notifications")))
        controller.expand("notifications")
        controller.setUserHold(true)
        controller.onUserInteraction()
        controller.setUserHold(false)
        scheduler.runAll()
        assertEquals(IslandStage.Expanded, stage)
        controller.setItems("media", listOf(item("media")))
        controller.expand("media")
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }
    @Test fun onlyExplicitExpansionNotifiesManualReading() {
        val manual = mutableListOf<String>()
        controller.onManualExpand = { manual += it }
        controller.setItems("notifications", listOf(item("chat")))
        controller.handle(PluginRequest.Expand("chat"))
        assertTrue(manual.isEmpty())
        controller.collapse()
        controller.onTap("chat")
        assertEquals(listOf("chat"), manual)
        controller.collapse()
        controller.handle(PluginRequest.Expand("chat", manual = true))
        assertEquals(listOf("chat", "chat"), manual)
    }

    @Test fun manualReaderCanSuppressCardTimerWithoutDisablingAutomaticTimeout() {
        var reading = false
        controller.expandedTimeoutMs = 1000L
        controller.managesOwnTimeout = { reading && it == "chat" }
        controller.onManualExpand = { reading = true }
        controller.setItems("notifications", listOf(item("chat")))
        controller.handle(PluginRequest.Expand("chat"))
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
        controller.onTap("chat")
        scheduler.runAll()
        assertEquals(IslandStage.Expanded, stage)
        controller.collapse()
        reading = false
        assertEquals(IslandStage.Compact, stage)
        controller.handle(PluginRequest.Expand("chat"))
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun tappingAnAutomaticLinePreviewStartsManualReading() {
        var manual = 0
        controller.onManualExpand = { manual++ }
        controller.setItems("notifications", listOf(item("chat")))
        controller.peek("chat", 500L)
        assertEquals(IslandStage.Line, stage)
        assertEquals(0, manual)
        assertTrue(controller.onTap(null))
        assertEquals(IslandStage.Expanded, stage)
        assertEquals(1, manual)
    }

}

package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.model.NotificationActionItem
import com.sameerasw.essentials.island.model.DisplayRule
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandDisplayPolicy
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.IslandShadeHost
import com.sameerasw.essentials.island.model.NotificationEdgeStart
import com.sameerasw.essentials.island.model.NotificationGestures
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.RuleTarget
import com.sameerasw.essentials.island.model.ScreenMode
import com.sameerasw.essentials.island.model.capturePanelVisibility
import com.sameerasw.essentials.island.model.edgePanelCanStayOpen
import com.sameerasw.essentials.island.model.PanelAction
import com.sameerasw.essentials.ui.features.display.sheets.usesAppPanel
import com.sameerasw.essentials.island.service.EdgeDrag
import com.sameerasw.essentials.island.service.notificationEdgeDrag
import com.sameerasw.essentials.island.service.notificationEdgeFrame
import com.sameerasw.essentials.island.service.quickNotificationPanelItem
import com.sameerasw.essentials.island.service.zone
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationGesturesTest {
    @Test fun silentQuickPanelIsOptInAndPreservesLegacyGesturePreferences() {
        val legacy = NotificationGestures.parse("QUICK,DEFAULT,SELECTED,DEFAULT,50,true,true", false)
        assertEquals(false, legacy.quickShowSilent)
        val enabled = legacy.copy(quickShowSilent = true)
        assertEquals(enabled, NotificationGestures.parse(enabled.encode(), false))
        assertEquals(legacy, NotificationGestures.parse(enabled.copy(quickShowSilent = false).encode(), false))
    }

    @Test fun accessibilityStartupCreatesQuickPanelWithoutOpeningIt() {
        val content = ExpandedContent { error("The panel must not render during service creation") }
        val panel = quickNotificationPanelItem(content)

        assertEquals(content, panel.expanded)
        assertEquals(false, panel.compactVisible)
        assertEquals(1, panel.compact.size)
    }

    @Test fun leftHalfInVideoFollowsThePanelAndLeavesAndroidGesturesAlone() {
        for (width in listOf(1080, 2400)) for (barHeight in listOf(0, 96)) {
            val fullscreen = barHeight == 0
            for (panel in NotificationGestures.panels) {
                val gestures = NotificationGestures(panel = panel, edge = 50, hold = PanelAction.OFF)
                assertEquals(panel != PanelAction.SYSTEM, gestures.interceptsEdge(fullscreen, disableInFullscreen = false))
                assertEquals(!fullscreen && panel != PanelAction.SYSTEM,
                    gestures.interceptsEdge(fullscreen, disableInFullscreen = true))
                val zone = notificationEdgeFrame(width, gestures.edge, barHeight, 36, false)!!.zone(width, gestures.right)
                assertEquals(0, zone.left)
                assertEquals(width / 2, zone.right)
                assertEquals(EdgeDrag.OPEN, notificationEdgeDrag(18f, 90f, 72f))
                assertEquals(panel, gestures.resolve(PanelAction.SELECTED))
                assertEquals(PanelAction.OFF, gestures.resolve(gestures.hold))
            }
        }
    }

    @Test fun legacyPanelSelectionOnlyChangesTheDefaultDestination() {
        for (enabled in listOf(false, true)) {
            val gestures = NotificationGestures.parse(null, enabled)
            assertEquals(if (enabled) PanelAction.QUICK else PanelAction.ESSENTIALS, gestures.resolve(gestures.hold))
            assertEquals(0, gestures.edge)
        }
    }

    @Test fun legacyTapAndSwipeOverridesAreIgnoredWithoutChangingPanelHoldOrEdge() {
        val gestures = NotificationGestures.parse("SYSTEM,OFF,QUICK,SELECTED,50,true,true", false)
        assertEquals(PanelAction.SYSTEM, gestures.panel)
        assertEquals(PanelAction.QUICK, gestures.resolve(gestures.hold))
        assertEquals(50, gestures.edge)
        assertEquals(true, gestures.right)
        assertEquals(NotificationEdgeStart.BELOW, gestures.edgeStart)
        assertEquals("SYSTEM,DEFAULT,QUICK,DEFAULT,50,true,true", gestures.encode())
        assertEquals(gestures, NotificationGestures.parse(gestures.encode(), true))
    }

    @Test fun startProfilesPreserveTheSelectedSideAndLegacyBelowChoice() {
        val old = NotificationGestures.parse("QUICK,DEFAULT,SELECTED,OFF,50,true", false)
        val below = NotificationGestures.parse("QUICK,DEFAULT,SELECTED,OFF,50,true,true", false)
        assertEquals(NotificationEdgeStart.AUTO, old.edgeStart)
        assertEquals(old.copy(edgeStart = NotificationEdgeStart.BELOW), below)
        assertEquals(false, old.startsBelowStatusBar(landscape = false))
        assertEquals(true, old.startsBelowStatusBar(landscape = true))
        assertEquals(true, below.startsBelowStatusBar(landscape = false))
        val top = old.copy(edgeStart = NotificationEdgeStart.TOP)
        assertEquals(false, top.startsBelowStatusBar(landscape = true))
        assertEquals(top, NotificationGestures.parse(top.encode(), false))
    }

    @Test fun panelOptionsFollowGestureOverridesAndQuickPanelFallback() {
        val system = NotificationGestures(panel = PanelAction.SYSTEM, edge = 50)
        assertEquals(false, system.usesAppPanel())
        assertEquals(false, NotificationGestures.parse("SYSTEM,QUICK,OFF,ESSENTIALS", false).usesAppPanel())
        assertEquals(true, system.copy(hold = PanelAction.QUICK).usesAppPanel())
        assertEquals(true, system.copy(panel = PanelAction.QUICK).usesAppPanel())
        assertEquals(50, system.edge)
    }

    @Test fun edgeDispatchUsesTheSelectedPanelNotTheHoldOverride() {
        val original = IslandShade.gestures
        val callback = IslandShade.openPanel
        val opened = mutableListOf<Triple<PanelAction, Float, Boolean>>()
        try {
            IslandShade.openPanel = { action, origin, fromEdge -> opened += Triple(action, origin, fromEdge) }
            IslandShade.gestures = NotificationGestures(panel = PanelAction.QUICK, hold = PanelAction.ESSENTIALS)
            IslandShade.dispatch(PanelAction.SELECTED, 10f, fromEdge = true)
            IslandShade.dispatch(IslandShade.gestures.hold, 0f)
            assertEquals(listOf(Triple(PanelAction.QUICK, 10f, true), Triple(PanelAction.ESSENTIALS, 0f, false)), opened)
        } finally {
            IslandShade.gestures = original
            IslandShade.openPanel = callback
        }
    }

    @Test fun openPanelKeepsItsScreenModeWhileApplyingCurrentRules() {
        val fullscreenRule = DisplayRule(RuleTarget(ScreenMode.FULLSCREEN, source = "chat"), Presentation.HIDDEN)
        val windowedRule = DisplayRule(RuleTarget(ScreenMode.WINDOWED, source = "mail"), Presentation.HIDDEN)
        var policy = IslandDisplayPolicy(listOf(fullscreenRule, windowedRule))
        var fullscreen = false
        val allowed = { source: String, atFullscreen: Boolean ->
            policy.resolve("notifications", source, "video", true, atFullscreen) != Presentation.HIDDEN
        }
        val panel = capturePanelVisibility(fullscreen, allowed)
        fullscreen = true
        assertEquals(false, allowed("chat", fullscreen))
        assertEquals(true, panel("chat"))
        assertEquals(false, panel("mail"))

        val fullscreenPanel = capturePanelVisibility(fullscreen, allowed)
        fullscreen = false
        assertEquals(true, fullscreenPanel("mail"))
        assertEquals(false, fullscreenPanel("chat"))

        val hidden = DisplayRule(RuleTarget(ScreenMode.ALWAYS, source = "mail"), Presentation.HIDDEN)
        policy = IslandDisplayPolicy(listOf(hidden))
        assertEquals(false, fullscreenPanel("mail"))
    }

    @Test fun openEdgePanelDoesNotOutliveLockOrNotificationAccess() {
        assertEquals(true, edgePanelCanStayOpen(enabled = true, screenOff = false, locked = false))
        assertEquals(false, edgePanelCanStayOpen(enabled = true, screenOff = true, locked = false))
        assertEquals(false, edgePanelCanStayOpen(enabled = true, screenOff = false, locked = true))
        assertEquals(false, edgePanelCanStayOpen(enabled = false, screenOff = false, locked = false))
    }

    @Test fun closingDuringInitializationDoesNotMountThePanel() {
        val changes = mutableListOf<Boolean>()
        val originalHost = IslandShade.host
        val callback = IslandShade.onOpenChanged
        try {
            IslandShade.host = object : IslandShadeHost {
                override fun onShadeOpened() = IslandShade.close()
                override fun onShadeClosed() = Unit
                override fun open(key: String) = Unit
                override fun dismiss(key: String) = Unit
                override fun dismissGroup(keys: List<String>) = Unit
                override fun snooze(key: String) = Unit
                override fun undo() = Unit
                override fun reply(key: String, action: NotificationActionItem, text: String) = Unit
                override fun runAction(key: String, action: NotificationActionItem) = Unit
                override fun clearAll() = Unit
            }
            IslandShade.onOpenChanged = { changes += it }
            IslandShade.open(10f, fromEdge = true, quick = true)
            assertEquals(listOf(false), changes)
            assertEquals(false, IslandShade.isOpen)
            assertEquals(false, IslandShade.fromEdge)
        } finally {
            IslandShade.close()
            IslandShade.host = originalHost
            IslandShade.onOpenChanged = callback
        }
    }

    @Test fun unsupportedPreferencesCannotSelectRecursiveActionsOrAnInvalidWidth() {
        assertEquals(NotificationGestures(), NotificationGestures.parse("SELECTED,unknown,DEFAULT,?,bad", false))
        assertEquals(100, NotificationGestures.parse(",,,,120", false).edge)
        assertEquals(0, NotificationGestures.parse(",,,,-1", false).edge)
    }
}

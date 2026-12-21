package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.NotificationGestures
import com.sameerasw.essentials.island.model.PanelAction
import com.sameerasw.essentials.ui.features.display.sheets.usesAppPanel
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationGesturesTest {
    @Test fun legacyPanelSelectionOnlyChangesTheDefaultDestination() {
        for (enabled in listOf(false, true)) {
            val gestures = NotificationGestures.parse(null, enabled)
            assertEquals(if (enabled) PanelAction.QUICK else PanelAction.ESSENTIALS, gestures.resolve(gestures.hold))
            assertEquals(PanelAction.DEFAULT, gestures.tap)
            assertEquals(PanelAction.DEFAULT, gestures.swipe)
            assertEquals(0, gestures.edge)
        }
    }

    @Test fun explicitActionsStayIndependentWhenThePreferredPanelChanges() {
        val gestures = NotificationGestures.parse("SYSTEM,OFF,QUICK,SELECTED,50,true", false)
        assertEquals(PanelAction.OFF, gestures.resolve(gestures.tap))
        assertEquals(PanelAction.QUICK, gestures.resolve(gestures.hold))
        assertEquals(PanelAction.SYSTEM, gestures.resolve(gestures.swipe))
        assertEquals(50, gestures.edge)
        assertEquals(true, gestures.right)
    }

    @Test fun belowBarFallbackIsOptInAndPreservesTheSelectedSide() {
        val old = NotificationGestures.parse("QUICK,DEFAULT,SELECTED,OFF,50,true", false)
        val below = NotificationGestures.parse("QUICK,DEFAULT,SELECTED,OFF,50,true,true", false)
        assertEquals(false, old.belowStatusBar)
        assertEquals(old.copy(belowStatusBar = true), below)
    }

    @Test fun panelOptionsFollowGestureOverridesAndQuickPanelFallback() {
        val system = NotificationGestures(panel = PanelAction.SYSTEM, edge = 50)
        assertEquals(false, system.usesAppPanel())
        assertEquals(true, system.copy(tap = PanelAction.ESSENTIALS).usesAppPanel())
        assertEquals(true, system.copy(hold = PanelAction.QUICK).usesAppPanel())
        assertEquals(true, system.copy(swipe = PanelAction.ESSENTIALS).usesAppPanel())
        assertEquals(true, system.copy(panel = PanelAction.QUICK).usesAppPanel())
        assertEquals(50, system.edge)
    }

    @Test fun unsupportedPreferencesCannotSelectRecursiveActionsOrAnInvalidWidth() {
        assertEquals(NotificationGestures(), NotificationGestures.parse("SELECTED,unknown,DEFAULT,?,bad", false))
        assertEquals(100, NotificationGestures.parse(",,,,120", false).edge)
        assertEquals(0, NotificationGestures.parse(",,,,-1", false).edge)
    }
}

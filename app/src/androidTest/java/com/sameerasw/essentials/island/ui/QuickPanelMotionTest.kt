package com.sameerasw.essentials.island.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickPanelMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun panelContentsStayMountedUntilExitSettles() {
        val open = mutableStateOf(true)
        var exits = 0
        compose.setContent {
            QuickPanelMotion(open.value, IslandLayoutSpec(), compactWidthPx = 0, onExited = { exits++ }, scrim = {}) {
                Text("Notification")
            }
        }
        compose.onNodeWithText("Notification").assertExists()

        compose.mainClock.autoAdvance = false
        compose.runOnIdle { open.value = false }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Notification").assertExists()
        compose.runOnIdle { assertEquals(0, exits) }

        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Notification").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, exits) }
    }
}

package com.sameerasw.essentials.island.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.model.ShadeEntry
import com.sameerasw.essentials.island.plugins.notifications.NotificationPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickNotificationPanelTest {
    @get:Rule val compose = createComposeRule()

    private val scope = object : IslandExpandedScope {
        override val spec = IslandLayoutSpec()
        override val accent = Color.White
        override fun collapse() = error("Unexpected collapse")
        override fun dismiss() = error("Unexpected dismissal")
        override fun openApp() = error("Unexpected launch")
        override fun setTextInput(active: Boolean) = Unit
        override fun keepAlive() = Unit
    }

    @Test fun detailsSurviveAnUpdateAndOnlyTheIconLaunchesTheSource() {
        val alert = ActiveNotificationAlert("a", "mail", "Inbox", "Short", null, null, expandedText = "Full message")
        val rows = mutableStateOf(listOf(alert))
        val launches = mutableListOf<String>()
        val cleared = mutableListOf<List<ActiveNotificationAlert>>()
        compose.setContent {
            NotificationPanel(scope, rows.value, { cleared.add(it) }, { row ->
                ShadeEntry(row.key, "Mail", row.title, row.text, row.text, row.timestamp, null, null,
                    emptyList(), true, false, false, null, null, {}, {})
            }, { launches.add(it.key) }) {}
        }
        compose.onNodeWithText("Inbox").performTouchInput { click() }
        compose.onNodeWithText("Full message").assertIsDisplayed()
        compose.runOnIdle { rows.value = listOf(alert.copy(expandedText = "Updated message")) }
        compose.onNodeWithText("Updated message").assertIsDisplayed()
        compose.onNodeWithText("Inbox").performTouchInput { click() }
        compose.onNodeWithText("Short").assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String>(), launches) }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithContentDescription(context.getString(R.string.panel_open_notification)).performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.label_clear_all)).performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(listOf("a"), launches)
            assertEquals(listOf(rows.value), cleared)
        }
    }
}

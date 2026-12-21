package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.plugins.notifications.GroupNotificationRow
import com.sameerasw.essentials.island.plugins.notifications.NotificationGroupList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationGroupListTest {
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

    @Test fun tappingCarouselCountOpensTheListWithoutCycling() {
        val browsing = mutableStateOf(false)
        val rows = listOf(
            GroupNotificationRow("first", "Alert", "First offer"),
            GroupNotificationRow("second", "Alert", "Second offer"),
        )
        val selected = mutableListOf<String>()
        compose.setContent {
            Column {
                IslandStackPill(
                    icons = listOf(StackIcon(
                        "group:pepper",
                        current = true,
                        onSelect = { error("A badge tap must not cycle") },
                        groupSize = 2,
                        onGroupTap = { browsing.value = true },
                    ) {}),
                    iconSize = 34.dp,
                    interactive = true,
                )
                if (browsing.value) NotificationGroupList(scope, "Pepper", rows) { selected.add(it) }
            }
        }

        compose.onNodeWithText("Second offer").assertDoesNotExist()
        compose.onNodeWithText("2").performTouchInput { click() }
        compose.onNodeWithText("First offer").assertIsDisplayed()
        compose.onNodeWithText("Second offer").assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf("second"), selected) }
    }

    @Test fun matchingTitlesStillOpenTheChosenMemberAndRemovedRowsDisappear() {
        val first = GroupNotificationRow("first", "Alert", "First offer")
        val second = GroupNotificationRow("second", "Alert", "Second offer")
        val rows = mutableStateOf(listOf(first, second))
        val selected = mutableListOf<String>()
        compose.setContent {
            NotificationGroupList(scope, "Pepper", rows.value) { selected.add(it) }
        }

        compose.onNodeWithText("First offer").assertIsDisplayed()
        compose.onNodeWithText("Second offer").assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(listOf("second"), selected)
            rows.value = listOf(first)
        }
        compose.onNodeWithText("Second offer").assertDoesNotExist()
        compose.onNodeWithText("First offer").assertIsDisplayed()
    }
}

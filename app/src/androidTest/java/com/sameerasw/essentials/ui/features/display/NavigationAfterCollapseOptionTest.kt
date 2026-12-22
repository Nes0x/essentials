package com.sameerasw.essentials.ui.features.display

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.features.display.sheets.NavigationAfterCollapseOption
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationAfterCollapseOptionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun switchRemainsAvailableAndKeepsItsOwnChoiceWhenShortPreviewsAreOff() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val title = app.getString(R.string.island_navigation_peek_after_expand_title)
        val explanation = app.getString(R.string.island_navigation_peek_requires_line)
        val lineEnabled = mutableStateOf(false)
        val checked = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                NavigationAfterCollapseOption(lineEnabled.value, checked.value) { checked.value = it }
            }
        }
        compose.onNodeWithText(title).assertExists()
        compose.onNodeWithText(explanation).assertExists()
        compose.onNode(hasText(title) and hasClickAction()).performClick()
        compose.runOnIdle {
            assertTrue(checked.value)
            assertFalse(lineEnabled.value)
            lineEnabled.value = true
        }
        compose.onNodeWithText(title).assertExists()
        compose.onNodeWithText(explanation).assertDoesNotExist()
        compose.runOnIdle { assertTrue(checked.value) }
    }
}

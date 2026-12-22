package com.sameerasw.essentials.ui.features.display

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BriefSettingsSectionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun enablingRevealsSettingsInlineWithoutAGear() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val title = app.getString(R.string.island_brief_title)
        compose.setContent {
            MaterialTheme {
                var enabled by remember { mutableStateOf(false) }
                BriefSettingsSection(enabled, { enabled = it }, null) { Text("Inline options") }
            }
        }
        compose.onNodeWithText("Inline options").assertDoesNotExist()
        val toggle = compose.onNode(hasText(title) and hasClickAction())
        toggle.performClick()
        compose.onNodeWithText("Inline options").assertExists()
        compose.onNodeWithContentDescription(app.getString(R.string.content_desc_feature_settings, title)).assertDoesNotExist()
        toggle.performClick()
        compose.onNodeWithText("Inline options").assertDoesNotExist()
    }
}

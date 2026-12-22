package com.sameerasw.essentials.ui.core.cards

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IconToggleSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun settingsCanRemainAvailableWhenSourceIsOff() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        var opened = 0
        var toggled = 0
        val title = app.getString(R.string.island_notification_source_title)
        compose.setContent {
            MaterialTheme {
                IconToggleItem(
                    title = title,
                    isChecked = false,
                    onSettingsClick = { opened++ },
                    showSettingsWhenOff = true,
                    onCheckedChange = { toggled++ },
                )
            }
        }
        compose.onNodeWithContentDescription(app.getString(R.string.content_desc_feature_settings, title)).performClick()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertEquals(0, toggled)
        }
    }
}

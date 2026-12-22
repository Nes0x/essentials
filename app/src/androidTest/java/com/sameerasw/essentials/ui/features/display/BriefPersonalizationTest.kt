package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.plugins.brief.BriefContentVisibility
import com.sameerasw.essentials.island.plugins.brief.BriefPart
import com.sameerasw.essentials.island.plugins.brief.BriefScrollableSections
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BriefPersonalizationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lastSectionCanBeReachedOnAShortDisplay() {
        compose.setContent {
            MaterialTheme {
                BriefScrollableSections(100.dp, {}) {
                    repeat(5) { index ->
                        Box(Modifier.height(64.dp)) { Text("Section $index") }
                    }
                }
            }
        }
        compose.onNodeWithText("Section 4").performScrollTo().assertIsDisplayed()
    }

    @Test fun clockSwitchDoesNotChangeTheDateOrOtherSections() {
        val state = mutableStateOf(BriefContentVisibility())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            MaterialTheme {
                BriefPartToggle(BriefPart.CLOCK, R.string.island_brief_header_clock, R.drawable.rounded_schedule_24,
                    state.value, { part, shown -> state.value = state.value.with(part, shown) })
            }
        }
        compose.onNode(hasText(context.getString(R.string.island_brief_header_clock)) and hasClickAction()).performClick()
        compose.runOnIdle {
            assertFalse(state.value.shows(BriefPart.CLOCK))
            assertTrue(state.value.shows(BriefPart.DATE))
            assertTrue(state.value.shows(BriefPart.NOTIFICATIONS))
        }
    }
}

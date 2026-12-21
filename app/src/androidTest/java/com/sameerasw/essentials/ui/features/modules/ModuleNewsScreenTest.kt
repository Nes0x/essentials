package com.sameerasw.essentials.ui.features.modules

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.ModuleNews
import com.sameerasw.essentials.domain.ModuleNewsSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModuleNewsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun openingModuleKeepsOtherUpdatesUnreadAndBackReturnsToOverview() {
        val first = ModuleNews.entries.first()
        val second = ModuleNews.entries.first { it.featureId != first.featureId && it.featureId != null }
        val followUp = first.copy(id = "follow-up", source = ModuleNewsSource.UPSTREAM)
        val read = mutableStateOf(emptySet<String>())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            ModuleNewsContent(
                catalog = listOf(first, second, followUp),
                read = read.value,
                hidden = emptySet(),
                paused = emptySet(),
                onBack = { error("Back from details must return to the overview") },
                onMarkRead = { read.value = ModuleNews.acknowledge(read.value, it) },
            )
        }

        compose.onNodeWithText(context.getString(first.title)).performClick()
        compose.onNodeWithText(context.getString(R.string.whats_new_fork_heading)).assertExists()
        compose.onNodeWithText(context.getString(R.string.whats_new_upstream_heading)).assertExists()
        compose.runOnIdle { assertEquals(emptySet<String>(), read.value) }
        compose.onNodeWithText(context.getString(R.string.modules_news_read)).performClick()
        compose.runOnIdle { assertEquals(setOf(first.id, followUp.id), read.value) }
        compose.onNodeWithContentDescription(context.getString(R.string.action_back)).performClick()
        compose.onNodeWithText(context.getString(R.string.modules_news_title)).assertExists()
        compose.onNodeWithText(context.getString(second.title)).assertExists()
    }
}

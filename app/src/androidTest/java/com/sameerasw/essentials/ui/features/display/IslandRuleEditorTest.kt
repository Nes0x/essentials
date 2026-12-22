package com.sameerasw.essentials.ui.features.display

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.DisplayRule
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.PROVIDER_RULE_GROUP
import com.sameerasw.essentials.island.model.ProviderSurface
import com.sameerasw.essentials.island.model.RuleTarget
import com.sameerasw.essentials.island.model.ScreenMode
import com.sameerasw.essentials.island.model.VisibilityException
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IslandRuleEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun fullscreenEditorReplacesListAndOnlyPersistsOnSave() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("rule_editor_test_$name", Context.MODE_PRIVATE)
        }
        val settings = SettingsRepository(context)
        val key = SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1
        val original = DisplayRule(RuleTarget(ScreenMode.ALWAYS), Presentation.COMPACT)
        settings.putString(key, original.encode())
        fun click(label: Int, scroll: Boolean = false) {
            val node = compose.onNode(hasText(app.getString(label)) and hasClickAction())
            if (scroll) node.performScrollTo()
            node.performClick()
        }
        fun how() {
            compose.onNode(hasText(app.getString(R.string.island_rule_step_how)) and hasClickAction()).performClick()
        }
        try {
            compose.setContent {
                MaterialTheme {
                    var editorOpen by remember { mutableStateOf(false) }
                    var serializedRule by remember { mutableStateOf<String?>(null) }
                    if (editorOpen) {
                        IslandRuleScreen(serializedRule, onClose = { editorOpen = false }, settings = settings)
                    } else {
                        IslandRuleList(settings = settings, onBack = {}, onCheck = {}, onOpenDefaults = {}, onOpenRule = {
                            serializedRule = it
                            editorOpen = true
                        })
                    }
                }
            }
            val editButton = compose.onNode(hasContentDescription(app.getString(R.string.island_rule_edit)))
            editButton.performClick()
            compose.onNode(isDialog()).assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.island_rule_title)).assertDoesNotExist()
            click(R.string.island_rule_step_content)
            compose.onNodeWithText(app.getString(R.string.island_rule_save)).assertDoesNotExist()
            click(R.string.island_rule_back)
            click(R.string.island_rule_step_when)
            click(R.string.island_rule_back)
            how()
            click(R.string.island_rule_editor_presentation, scroll = true)
            click(R.string.island_rule_expanded, scroll = true)
            click(R.string.island_rule_back)
            click(R.string.island_rule_exception_short, scroll = true)
            click(R.string.island_rule_exception_fullscreen, scroll = true)
            click(R.string.island_rule_back)
            compose.runOnIdle { assertEquals(listOf(original), DisplayRule.read(settings.getString(key))) }
            click(R.string.island_rule_back)
            click(R.string.island_rule_step_review)
            compose.onNodeWithText(app.getString(R.string.island_rule_review_title)).assertExists()
            compose.onNodeWithText(app.getString(R.string.island_rule_options_inheritance)).assertDoesNotExist()
            compose.onNodeWithTag("rule_review_priority").performScrollTo().performClick()
            compose.onNodeWithText(app.getString(R.string.island_rule_options_inheritance)).assertExists()
            val inherited = listOf(
                R.string.island_rule_grouping, R.string.island_rule_group_icon, R.string.island_rule_pulse,
                R.string.island_rule_panel_layout, R.string.island_rule_carousel_layout,
            ).joinToString(", ") { app.getString(it) }
            compose.onNodeWithText(app.getString(R.string.island_rule_review_inherited, inherited)).assertExists()
            compose.onNodeWithText(app.getString(R.string.island_rule_name)).performScrollTo().performTextInput("Travel alerts")
            compose.runOnIdle { assertEquals(listOf(original), DisplayRule.read(settings.getString(key))) }
            click(R.string.island_rule_save)
            compose.runOnIdle {
                assertEquals(
                    listOf(original.copy(presentation = Presentation.EXPANDED, exceptions = setOf(VisibilityException.FULLSCREEN), name = "Travel alerts")),
                    DisplayRule.read(settings.getString(key)),
                )
            }
            compose.onNodeWithText(app.getString(R.string.island_rule_title)).assertExists()
            compose.onNodeWithText("Travel alerts").assertExists()
            click(R.string.island_rule_add)
            compose.onNode(isDialog()).assertDoesNotExist()
            compose.onNode(hasContentDescription(app.getString(R.string.content_desc_back))).performClick()
            compose.onNodeWithText(app.getString(R.string.island_rule_title)).assertExists()
        } finally {
            settings.remove(key)
        }
    }
    @Test
    fun checkerShowsOneResultWithoutEditingRules() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsRepository(object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("rule_check_$name", Context.MODE_PRIVATE)
        })
        val key = SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1
        val rule = DisplayRule(RuleTarget(ScreenMode.BOTH), Presentation.HIDDEN, name = "Landscape test")
        settings.putString(key, rule.encode())
        try {
            compose.setContent {
                MaterialTheme { IslandRuleCheckScreen(onBack = {}, settings = settings) }
            }
            compose.onNode(isDialog()).assertDoesNotExist()
            compose.onNodeWithTag("rule_preview_result").assertExists()
            compose.onNodeWithText("Landscape test").assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.island_rule_landscape)).performClick()
            compose.onNodeWithText(app.getString(R.string.island_rule_fullscreen)).performClick()
            compose.onNodeWithText("Landscape test").assertExists()
            compose.runOnIdle { assertEquals(rule.encode(), settings.getString(key)) }
        } finally {
            settings.remove(key)
        }
    }

    @Test
    fun providerReviewKeepsSpecificIdScopedToOneApp() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsRepository(object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("provider_rule_review_$name", Context.MODE_PRIVATE)
        })
        val key = SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1
        val providerPackage = "pl.nes0x.taskerislandintergration"
        val rule = DisplayRule(
            RuleTarget(
                ScreenMode.ALWAYS,
                group = PROVIDER_RULE_GROUP,
                source = providerPackage,
                providerItemId = "weather",
                providerSurface = ProviderSurface.PILL,
            ),
            Presentation.EXPANDED,
            name = "Weather pill",
        )
        settings.putString(key, rule.encode())
        try {
            compose.setContent {
                MaterialTheme { IslandRuleScreen(rule.encode(), onClose = {}, settings = settings) }
            }
            compose.onNode(hasText(app.getString(R.string.island_rule_step_review)) and hasClickAction()).performClick()
            compose.onNodeWithText("Weather pill").assertExists()
            compose.onNodeWithText("weather").assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.island_rule_provider_action_help)).assertDoesNotExist()

            compose.onNodeWithTag("rule_review_content").performScrollTo().performClick()
            compose.onNodeWithText("weather").assertExists()
            compose.onNodeWithText(app.getString(R.string.island_rule_provider_pill)).assertExists()

            compose.onNodeWithTag("rule_review_how").performScrollTo().performClick()
            compose.onNodeWithText("weather").assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.island_rule_provider_action_help)).assertExists()
            compose.onNodeWithText(app.getString(R.string.island_rule_priority_help)).assertDoesNotExist()

            compose.onNodeWithTag("rule_review_priority").performScrollTo().performClick()
            compose.onNodeWithText(app.getString(R.string.island_rule_provider_action_help)).assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.island_rule_priority_help)).assertExists()
            compose.runOnIdle { assertEquals(listOf(rule), DisplayRule.read(settings.getString(key))) }
        } finally {
            settings.remove(key)
        }
    }

}

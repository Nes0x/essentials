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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.DisplayRule
import com.sameerasw.essentials.island.model.IslandHiding
import com.sameerasw.essentials.island.model.Presentation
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
            compose.onNode(hasText("3. ${app.getString(R.string.island_rule_step_how)}") and hasClickAction()).performClick()
        }
        try {
            compose.setContent {
                MaterialTheme {
                    var editorOpen by remember { mutableStateOf(false) }
                    var serializedRule by remember { mutableStateOf<String?>(null) }
                    if (editorOpen) {
                        IslandRuleScreen(serializedRule, onClose = { editorOpen = false }, settings = settings)
                    } else {
                        IslandRuleList(settings, IslandHiding(), onOpenRule = {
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
            how()
            click(R.string.island_rule_editor_presentation, scroll = true)
            click(R.string.island_rule_expanded, scroll = true)
            click(R.string.island_rule_back)
            click(R.string.island_rule_exception_short, scroll = true)
            click(R.string.island_rule_exception_fullscreen, scroll = true)
            click(R.string.island_rule_back)
            compose.runOnIdle { assertEquals(listOf(original), DisplayRule.read(settings.getString(key))) }
            click(R.string.island_rule_save)
            compose.runOnIdle {
                assertEquals(
                    listOf(original.copy(presentation = Presentation.EXPANDED, exceptions = setOf(VisibilityException.FULLSCREEN))),
                    DisplayRule.read(settings.getString(key)),
                )
            }
            compose.onNodeWithText(app.getString(R.string.island_rule_title)).assertExists()
            click(R.string.island_rule_add)
            compose.onNode(isDialog()).assertDoesNotExist()
            compose.onNode(hasContentDescription(app.getString(R.string.content_desc_back))).performClick()
            compose.onNodeWithText(app.getString(R.string.island_rule_title)).assertExists()
        } finally {
            settings.remove(key)
        }
    }
}

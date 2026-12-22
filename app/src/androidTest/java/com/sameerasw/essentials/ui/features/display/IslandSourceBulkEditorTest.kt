package com.sameerasw.essentials.ui.features.display

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IslandSourceBulkEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun editAllAppliesOnlySelectedFieldsAfterConfirmation() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("source_bulk_test_$name", Context.MODE_PRIVATE)
        }
        val settings = SettingsRepository(context)
        val rules = SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1
        val originalRules = "always|notifications"
        settings.putString(rules, originalRules)
        settings.setIslandLockMode("alarm", SettingsRepository.ISLAND_LOCK_LOCKED)
        settings.setIslandLockMode("battery", SettingsRepository.ISLAND_LOCK_ALWAYS)
        settings.setIslandLauncherMode("alarm", SettingsRepository.ISLAND_LAUNCHER_ONLY)
        settings.setIslandLauncherMode("battery", SettingsRepository.ISLAND_LAUNCHER_HIDE)

        compose.setContent {
            MaterialTheme {
                IslandRuleSourceList(onBack = {}, onOpenSource = {}, settings = settings)
            }
        }
        fun click(label: Int) {
            compose.onNode(hasText(app.getString(label)) and hasClickAction()).performClick()
        }
        click(R.string.island_source_bulk_title)
        click(R.string.island_lock_mode_title)
        click(R.string.island_lock_mode_after_lock_screen)
        click(R.string.island_source_bulk_apply)
        assertEquals(SettingsRepository.ISLAND_LOCK_LOCKED, settings.getIslandLockMode("alarm"))

        click(R.string.action_cancel)
        compose.onNode(isDialog()).assertDoesNotExist()
        assertEquals(SettingsRepository.ISLAND_LOCK_ALWAYS, settings.getIslandLockMode("battery"))

        click(R.string.island_source_bulk_apply)
        compose.onNodeWithText(app.getString(R.string.island_source_bulk_confirm)).assertExists()
        compose.onNode(
            hasText(app.getString(R.string.island_source_bulk_apply)) and hasClickAction() and
                androidx.compose.ui.test.hasAnyAncestor(isDialog()),
        ).performClick()
        compose.onNodeWithText(app.getString(R.string.island_rule_sources_title)).assertExists()
        assertEquals(SettingsRepository.ISLAND_LOCK_UNLOCKED, settings.getIslandLockMode("alarm"))
        assertEquals(SettingsRepository.ISLAND_LOCK_UNLOCKED, settings.getIslandLockMode("battery"))
        assertEquals(SettingsRepository.ISLAND_LAUNCHER_ONLY, settings.getIslandLauncherMode("alarm"))
        assertEquals(SettingsRepository.ISLAND_LAUNCHER_HIDE, settings.getIslandLauncherMode("battery"))
        assertEquals(originalRules, settings.getString(rules))
    }
}

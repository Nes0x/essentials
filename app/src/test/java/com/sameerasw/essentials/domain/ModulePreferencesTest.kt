package com.sameerasw.essentials.domain

import com.sameerasw.essentials.domain.diy.Automation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModulePreferencesTest {
    @Test fun changingOneTabPreservesUnknownIdsAndFixedTabs() {
        val saved = setOf("FUTURE_TAB", DIYTabs.MODES.name)
        val paused = ModulePreferences.updateNames(saved, DIYTabs.DIY, false)
        assertEquals(saved + DIYTabs.DIY.name, paused)
        assertEquals(saved, ModulePreferences.updateNames(paused, DIYTabs.DIY, true))
        assertEquals(saved, ModulePreferences.updateNames(saved, DIYTabs.SETTINGS, false))
    }

    @Test fun pausedAutomationsAreUnavailableWithoutMutatingSavedRules() {
        val saved = listOf(
            Automation("enabled", Automation.Type.TRIGGER),
            Automation("disabled", Automation.Type.TRIGGER, isEnabled = false),
        )
        assertTrue(ModulePreferences.runtimeAutomations(saved, setOf(DIYTabs.DIY)).isEmpty())
        assertEquals(saved, ModulePreferences.runtimeAutomations(saved, emptySet()))
        assertEquals(saved, ModulePreferences.runtimeAutomations(saved, setOf(DIYTabs.MODES)))
        assertTrue(saved.first().isEnabled)
        assertEquals(false, saved.last().isEnabled)
    }
}

package com.sameerasw.essentials.domain

import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.brief.BriefPart
import com.sameerasw.essentials.domain.registry.AppSettingsRegistry
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.essentials.domain.registry.WhatsNewItem
import com.sameerasw.essentials.domain.registry.WhatsNewRegistry
import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_VISUALS_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewRegistryTest {
    @Test fun beta4HasItsOwnHighlights() {
        val version = "23.0-beta.4"
        val release = WhatsNewRegistry.releaseKey(version)
        val items = WhatsNewRegistry.releases.getValue(release)
        assertEquals(version, release)
        assertTrue(WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, SettingsRepository.KEY_ISLAND_BRIEF_KEEP_EXPANDED) in items)
        assertTrue(WhatsNewItem("Media chip") in items)
        assertEquals(items.size, items.toSet().size)
        val features = FeatureRegistry.ALL_FEATURES.map { it.id }.toSet()
        assertTrue(items.all { it.featureId in features })
    }

    @Test fun beta4HighlightsDoNotLeakIntoOtherVersions() {
        assertFalse(WhatsNewRegistry.releaseKey("23.0-beta.3") in WhatsNewRegistry.releases)
        assertEquals("22.1", WhatsNewRegistry.releaseKey("22.1"))
    }
    @Test fun shadeAndPreviewHighlightsAreScopedTo231() {
        val current = WhatsNewRegistry.releases.getValue("23.1")
        assertTrue(WhatsNewItem(ISLAND_BEHAVIOR_FEATURE_ID, "island_inline_peek") in current)
        assertTrue(WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notification_hub_options_island_notif_dismissal_undo") in current)
        assertTrue(WhatsNewItem("Text Snippets") in current)
        assertEquals(current.size, current.toSet().size)
    }

    @Test fun version232HighlightsRulesAndPanelsWithoutMarkingOldModuleControlsNew() {
        val release = WhatsNewRegistry.releaseKey("23.2")
        val current = WhatsNewRegistry.releases.getValue(release)
        assertEquals("23.2", release)
        assertEquals(
            setOf(
                WhatsNewItem(ISLAND_BEHAVIOR_FEATURE_ID, "island_display_rules"),
                WhatsNewItem(ISLAND_BEHAVIOR_FEATURE_ID, "island_rule_defaults"),
                WhatsNewItem("Island", "island_entry_notifications"),
                WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_hub"),
                WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_hub_panel"),
                WhatsNewItem(ISLAND_BRIEF_FEATURE_ID),
                WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_section_order"),
                WhatsNewItem(ISLAND_VISUALS_FEATURE_ID),
                WhatsNewItem(ISLAND_PLACEMENT_FEATURE_ID),
                WhatsNewItem("Media chip"),
                WhatsNewItem("Duo"),
            ) + BriefPart.entries.map { WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_part_${it.id}") },
            current.toSet(),
        )
        assertEquals(current.size, current.toSet().size)
        assertFalse(WhatsNewItem(WhatsNewRegistry.SETTINGS, AppSettingsRegistry.OPTIONAL_MODULES) in current)
    }

    @Test fun stableVersionHighlightsTimerStackingAndTheCurrentTaskerProvider() {
        val stable = WhatsNewRegistry.releases.getValue(WhatsNewRegistry.releaseKey("23.0"))
        assertTrue(WhatsNewItem("Island", "island_timer_options_island_timers_stack_title") in stable)
        assertTrue(WhatsNewItem("Island", "island_app_pl.nes0x.taskerislandintegration") in stable)
        assertEquals(stable.size, stable.toSet().size)
    }

    @Test fun stableVersionHighlightsForkSettingsAlongsideUpstream() {
        val stable = WhatsNewRegistry.releases.getValue("23.0")
        val beta = WhatsNewRegistry.releases.getValue("23.0-beta.4")
        val previous = WhatsNewRegistry.releases.getValue("22.1")
        val fork = listOf(
            WhatsNewItem(WhatsNewRegistry.SETTINGS, AppSettingsRegistry.OPTIONAL_MODULES),
            WhatsNewItem(WhatsNewRegistry.SETTINGS, AppSettingsRegistry.VISUAL_PRESETS),
            WhatsNewItem(ISLAND_BEHAVIOR_FEATURE_ID, "island_display_rules"),
            WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_hub_panel"),
            WhatsNewItem("Statusbar icons", "motorola_ims"),
        )
        assertTrue(fork.all { it in stable })
        assertTrue(fork.none { it in beta || it in previous })
    }
}

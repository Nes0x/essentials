package com.sameerasw.essentials.ui.navigation

import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_DURATION_FEATURE_ID
import org.junit.Assert.*
import org.junit.Test

class IslandSourceSettingsRouteTest {
    @Test fun legacySearchTargetsKeepTheirSourceAndHighlight() {
        for ((key, source) in listOf(
            "island_visibility_navigation_lock" to "navigation",
            "island_visibility_sound_mode_rotation" to "sound_mode",
            "island_visibility_brief_launcher" to "brief",
            "island_visibility_calls_lock" to "calls",
            "island_time_options_island_time_chip_title" to "time",
            "island_visibility_provider:pl.sample_app_island_time_chip_title" to "provider:pl.sample_app",
        )) {
            assertEquals(AppRoute.IslandRuleSource(source, key), islandSourceSettingsRoute(key))
        }
    }

    @Test fun generalSearchOpensSourceListAndFeatureOnlyLinksDoNotMove() {
        assertEquals(AppRoute.IslandRuleSources, islandSourceSettingsRoute(ISLAND_SOURCE_SETTINGS_SEARCH))
        assertNull(islandSourceSettingsRoute("island_visibility_devices_alerts_new"))
        assertNull(islandSourceSettingsRoute("island_visibility_unknown_lock"))
        assertNull(islandSourceSettingsRoute("island_visibility_provider:_lock"))
    }
    @Test fun displayRulesAndDefaultsKeepExistingEntryPoints() {
        assertEquals(AppRoute.IslandRules, islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, null))
        assertEquals(AppRoute.IslandRules, islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, "island_display_rules"))
        assertEquals(AppRoute.IslandRuleDefaults(), islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, ISLAND_DEFAULTS_SETTINGS_SEARCH))
        assertEquals(AppRoute.IslandRuleDefaults("island_keep_on_landscape"),
            islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, "island_keep_on_landscape"))
        assertEquals(AppRoute.IslandRuleDefaults("island_max_items"),
            islandDisplaySettingsRoute("Island", "island_max_items"))
        assertEquals(AppRoute.IslandRuleDefaults("foldable_hide_current_orientation_title_2"),
            islandDisplaySettingsRoute(ISLAND_PLACEMENT_FEATURE_ID, "foldable_hide_current_orientation_title_2"))
        assertEquals(AppRoute.IslandRuleSources,
            islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, ISLAND_SOURCE_SETTINGS_SEARCH))
        assertEquals(AppRoute.IslandRuleTiming("island_notif_keep_reading"),
            islandDisplaySettingsRoute(ISLAND_DURATION_FEATURE_ID, "island_notif_keep_reading"))
        assertNull(islandDisplaySettingsRoute(ISLAND_PLACEMENT_FEATURE_ID, "island_camera_position"))
    }
}

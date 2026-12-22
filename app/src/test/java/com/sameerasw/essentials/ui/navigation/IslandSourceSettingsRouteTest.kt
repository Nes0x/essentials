package com.sameerasw.essentials.ui.navigation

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
}

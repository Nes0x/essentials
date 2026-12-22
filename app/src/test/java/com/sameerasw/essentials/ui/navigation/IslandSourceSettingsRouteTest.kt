package com.sameerasw.essentials.ui.navigation

import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.IslandDefaultsCategory
import com.sameerasw.essentials.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_DURATION_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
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
    @Test fun movedBubbleAndAttachmentLinksOpenDefaults() {
        for (highlight in listOf(
            "island_keep_on_landscape",
            "island_secondary_bubble",
            "island_secondary_bubble_side",
            "island_secondary_bubble_side_title_picker",
            "island_secondary_bubbles_count",
            "island_secondary_bubble_split",
            "island_expanded_bubbles",
            "island_live_order_picker",
            "island_attachments",
        )) {
            assertEquals(AppRoute.IslandRuleDefaults(highlight),
                islandDisplaySettingsRoute(ISLAND_PLACEMENT_FEATURE_ID, highlight))
            assertEquals(AppRoute.IslandRuleDefaults(highlight),
                islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, highlight))
        }
        assertNull(islandDisplaySettingsRoute(ISLAND_PLACEMENT_FEATURE_ID, "island_landscape_top_spacing"))
    }
    @Test fun oldBriefAndTimingLinksKeepWorking() {
        assertEquals(AppRoute.IslandRuleDefaults("island_brief_enabled"),
            islandDisplaySettingsRoute("Island", "island_brief_enabled"))
        assertEquals(AppRoute.IslandRuleDefaults("island_brief_enabled"),
            islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, "island_brief_enabled"))
        for (highlight in listOf("island_catch_up", "island_catch_up_timeout")) {
            assertEquals(AppRoute.IslandRuleTiming(highlight),
                islandDisplaySettingsRoute(ISLAND_NOTIFICATIONS_FEATURE_ID, highlight))
        }
        assertNull(islandDisplaySettingsRoute(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_hub"))
    }
    @Test fun oldNotificationDisplayLinksOpenTheNotificationDefaultsCategory() {
        for (highlight in listOf(
            "island_notif_filter_apps",
            "island_notif_skip_chat_pictures",
            "island_notif_show_time",
            "island_bubbles",
            "island_notif_expand_apps",
            "island_notif_conversations",
            "island_notif_queue",
            "island_otp_timeout_ms",
            "island_notif_conceal_locked",
        )) {
            assertEquals(AppRoute.IslandRuleDefaults(highlight),
                islandDisplaySettingsRoute(ISLAND_NOTIFICATIONS_FEATURE_ID, highlight))
            assertEquals(IslandDefaultsCategory.NOTIFICATIONS, islandDefaultsCategoryForHighlight(highlight))
        }
        assertEquals(IslandDefaultsCategory.NOTIFICATIONS, islandDefaultsCategoryForHighlight("island_notif_peek_style"))
        assertEquals(IslandDefaultsCategory.BUBBLES, islandDefaultsCategoryForHighlight("island_attachments"))
        assertEquals(IslandDefaultsCategory.BRIEF, islandDefaultsCategoryForHighlight("island_brief_enabled"))
        assertEquals(IslandDefaultsCategory.VISIBILITY, islandDefaultsCategoryForHighlight("island_keep_on_landscape"))
        assertNull(islandDefaultsCategoryForHighlight(null))
        assertNull(islandDisplaySettingsRoute(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_hub_panel"))
    }
    @Test fun previousBriefPageAndSettingsLinksOpenTheInlineCategory() {
        assertEquals(AppRoute.IslandRuleDefaults("island_brief_enabled"),
            islandDisplaySettingsRoute(ISLAND_BRIEF_FEATURE_ID, null))
        for (highlight in listOf(
            "island_brief_enabled",
            "island_brief_translucent_cards",
            "island_brief_app_search",
            "island_brief_section_order",
        )) {
            assertEquals(AppRoute.IslandRuleDefaults(highlight),
                islandDisplaySettingsRoute(ISLAND_BRIEF_FEATURE_ID, highlight))
            assertEquals(IslandDefaultsCategory.BRIEF, islandDefaultsCategoryForHighlight(highlight))
        }
        assertEquals(AppRoute.IslandRuleSource("brief", "island_visibility_brief_lock"),
            islandDisplaySettingsRoute(ISLAND_BRIEF_FEATURE_ID, "island_visibility_brief_lock"))
    }
    @Test fun oldNavigationShortcutOpensTheActualVisibilitySetting() {
        val key = "island_navigation_options_island_navigation_hide_in_app_title"
        assertEquals(AppRoute.IslandRuleDefaults("island_navigation_hide_in_app"),
            islandDisplaySettingsRoute("Island", key))
        assertEquals(AppRoute.IslandRuleDefaults("island_navigation_hide_in_app"),
            islandDisplaySettingsRoute(ISLAND_BEHAVIOR_FEATURE_ID, key))
        assertNull(islandDisplaySettingsRoute("Island", "island_navigation_options_island_navigation_expand_title"))
    }
}

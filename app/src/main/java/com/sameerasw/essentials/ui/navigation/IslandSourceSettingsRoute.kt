package com.sameerasw.essentials.ui.navigation

import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.IslandDefaultsCategory
import com.sameerasw.essentials.ui.features.display.ISLAND_DURATION_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.STARLINK_CHIP_HIGHLIGHT
import com.sameerasw.essentials.ui.features.display.TIME_CHIP_HIGHLIGHT

internal const val ISLAND_DEFAULTS_SETTINGS_SEARCH = "island_display_defaults"
internal const val ISLAND_SOURCE_SETTINGS_SEARCH = "island_source_display_settings"
private const val VISIBILITY_PREFIX = "island_visibility_"
private val visibilityOptions = listOf(
    "_lock",
    "_launcher",
    "_rotation",
    "_island_brief_only_title",
    "_island_show_in_bubble_title",
    "_island_time_chip_title",
)

/** Keep old saved search links pointing at the same preference, now under Display rules. */
internal fun islandSourceSettingsRoute(highlight: String?): AppRoute.IslandRulePage? {
    when (highlight) {
        ISLAND_SOURCE_SETTINGS_SEARCH -> return AppRoute.IslandRuleSources
        TIME_CHIP_HIGHLIGHT -> return AppRoute.IslandRuleSource("time", highlight)
        STARLINK_CHIP_HIGHLIGHT -> return AppRoute.IslandRuleSource("starlink", highlight)
    }
    if (highlight == null || !highlight.startsWith(VISIBILITY_PREFIX)) return null
    val suffix = visibilityOptions.firstOrNull { highlight.endsWith(it) } ?: return null
    val id = highlight.removePrefix(VISIBILITY_PREFIX).removeSuffix(suffix)
    val known = id == "brief" || id == "calls" || IslandPriorityEntries.all.any { it.id == id } ||
        (IslandPriorityEntries.isProvider(id) && IslandPriorityEntries.providerPackage(id).isNotBlank())
    return if (known) AppRoute.IslandRuleSource(id, highlight) else null
}


private val notificationDisplayHighlights = setOf(
    "island_line_stage_enabled",
    "island_notif_peek_style",
    "island_notif_condensed_info_title_picker",
    "island_inline_peek",
    "island_suppress_system_heads_up",
    "island_notif_filter_apps",
    "action_select_apps",
    "island_notif_skip_silent",
    "island_notif_show_time",
    "island_notif_follow_dnd",
    "island_bubbles",
    "island_notif_peek_on_landscape",
    "island_notif_expand_apps",
    "island_notif_skip_chat_pictures",
    "island_notif_conversations",
    "island_notif_skip_shown",
    "island_notif_queue",
    "island_otp_enabled",
    "island_otp_tap_to_copy",
    "island_otp_dismiss_after_copy",
    "island_otp_timeout_ms",
    "island_otp_timeout_title",
    "island_otp_bypass_filter",
    "island_notif_conceal_locked",
    "island_notif_conceal_chat_pictures",
)
private val bubbleDisplayHighlights = setOf(
    "island_secondary_bubble",
    "island_secondary_bubble_side",
    "island_secondary_bubble_side_title_picker",
    "island_secondary_bubbles_count",
    "island_secondary_bubble_split",
    "island_expanded_bubbles",
    "island_live_order_picker",
    "island_attachments",
)

internal fun islandDefaultsCategoryForHighlight(highlight: String?): IslandDefaultsCategory? = when {
    highlight == null || highlight == ISLAND_DEFAULTS_SETTINGS_SEARCH -> null
    highlight == "island_brief_enabled" -> IslandDefaultsCategory.BRIEF
    highlight in notificationDisplayHighlights -> IslandDefaultsCategory.NOTIFICATIONS
    highlight in bubbleDisplayHighlights -> IslandDefaultsCategory.BUBBLES
    else -> IslandDefaultsCategory.VISIBILITY
}

internal fun islandDisplaySettingsRoute(featureId: String, highlight: String?): AppRoute.IslandRulePage? {
    islandSourceSettingsRoute(highlight)?.let { return it }
    if (featureId == ISLAND_DURATION_FEATURE_ID) return AppRoute.IslandRuleTiming(highlight)
    if (featureId == ISLAND_BEHAVIOR_FEATURE_ID) {
        return when (highlight) {
            null, "island_display_rules" -> AppRoute.IslandRules
            ISLAND_DEFAULTS_SETTINGS_SEARCH -> AppRoute.IslandRuleDefaults()
            else -> AppRoute.IslandRuleDefaults(highlight)
        }
    }
    val movedFromIsland = featureId == "Island" && highlight in setOf("island_max_items", "island_max_items_title_picker", "island_brief_enabled")
    val movedFromPlacement = featureId == ISLAND_PLACEMENT_FEATURE_ID &&
        highlight in setOf(
            "foldable_hide_current_orientation_title_2",
            "island_keep_on_landscape",
            "island_secondary_bubble",
            "island_secondary_bubble_side",
            "island_secondary_bubble_side_title_picker",
            "island_secondary_bubbles_count",
            "island_secondary_bubble_split",
            "island_expanded_bubbles",
            "island_live_order_picker",
            "island_attachments",
        )
    if (featureId == ISLAND_NOTIFICATIONS_FEATURE_ID) {
        if (highlight in setOf("island_catch_up", "island_catch_up_timeout")) return AppRoute.IslandRuleTiming(highlight)
        if (highlight in notificationDisplayHighlights) return AppRoute.IslandRuleDefaults(highlight)
    }
    return if (movedFromIsland || movedFromPlacement) AppRoute.IslandRuleDefaults(highlight) else null
}

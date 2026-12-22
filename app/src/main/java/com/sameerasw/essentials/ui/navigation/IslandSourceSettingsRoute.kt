package com.sameerasw.essentials.ui.navigation

import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_DURATION_FEATURE_ID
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
    val movedFromIsland = featureId == "Island" && highlight in setOf("island_max_items", "island_max_items_title_picker")
    val movedFromPlacement = featureId == ISLAND_PLACEMENT_FEATURE_ID &&
        highlight == "foldable_hide_current_orientation_title_2"
    return if (movedFromIsland || movedFromPlacement) AppRoute.IslandRuleDefaults(highlight) else null
}

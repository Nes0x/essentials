package com.sameerasw.essentials.ui.navigation

import com.sameerasw.essentials.domain.deeplink.IslandDisplaySettingLinks
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.IslandDefaultsCategory
import com.sameerasw.essentials.ui.features.display.ISLAND_DURATION_FEATURE_ID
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


internal fun islandDefaultsCategoryForHighlight(highlight: String?): IslandDefaultsCategory? = when {
    highlight == null || highlight == ISLAND_DEFAULTS_SETTINGS_SEARCH -> null
    highlight.startsWith("island_brief_") -> IslandDefaultsCategory.BRIEF
    highlight in IslandDisplaySettingLinks.notifications -> IslandDefaultsCategory.NOTIFICATIONS
    highlight in IslandDisplaySettingLinks.bubbles -> IslandDefaultsCategory.BUBBLES
    else -> IslandDefaultsCategory.VISIBILITY
}

internal fun islandDisplaySettingsRoute(featureId: String, highlight: String?): AppRoute.IslandRulePage? {
    islandSourceSettingsRoute(highlight)?.let { return it }
    if (featureId == ISLAND_BRIEF_FEATURE_ID) {
        return AppRoute.IslandRuleDefaults(highlight?.takeIf { it.startsWith("island_brief_") } ?: "island_brief_enabled")
    }
    if (featureId in setOf("Island", ISLAND_BEHAVIOR_FEATURE_ID) &&
        highlight == "island_navigation_options_island_navigation_hide_in_app_title"
    ) {
        return AppRoute.IslandRuleDefaults("island_navigation_hide_in_app")
    }
    val owner = IslandDisplaySettingLinks.ownerFor(featureId, highlight) ?: featureId
    if (owner == ISLAND_DURATION_FEATURE_ID) return AppRoute.IslandRuleTiming(highlight)
    if (owner == ISLAND_BEHAVIOR_FEATURE_ID) {
        return when (highlight) {
            null, "island_display_rules" -> AppRoute.IslandRules
            ISLAND_DEFAULTS_SETTINGS_SEARCH -> AppRoute.IslandRuleDefaults()
            else -> AppRoute.IslandRuleDefaults(highlight)
        }
    }
    return null
}

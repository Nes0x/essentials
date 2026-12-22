package com.sameerasw.essentials.domain

import android.content.Context
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_VISUALS_FEATURE_ID

internal enum class ModuleNewsSource(val heading: Int) {
    FORK(R.string.whats_new_fork_heading),
    UPSTREAM(R.string.whats_new_upstream_heading),
}

/** Append-only, user-visible change IDs. Never reuse an ID or tie it to the APK build number. */
internal data class ModuleNewsEntry(
    val id: String,
    val description: Int,
    val featureId: String? = null,
    val tab: DIYTabs? = null,
    val source: ModuleNewsSource = ModuleNewsSource.FORK,
) {
    init { require((featureId == null) != (tab == null)) }

    val title: Int
        get() = tab?.displayTitle ?: ModuleRegistry.features.getValue(checkNotNull(featureId)).title

    fun isUnavailable(features: Set<String>, tabs: Set<DIYTabs>): Boolean =
        featureId in features || tab in tabs
}

internal object ModuleNews {
    private const val KEY = "read_module_news"
    // Add entries only for meaningful user-visible changes; keep old entries for skipped releases.
    val entries = listOf(
        ModuleNewsEntry("battery-runtime-pause-1", R.string.modules_news_battery, featureId = ModuleRegistry.BATTERIES),
        ModuleNewsEntry("calendar-runtime-pause-1", R.string.modules_news_calendar, featureId = ModuleRegistry.CALENDAR),
        ModuleNewsEntry("diy-runtime-pause-1", R.string.modules_news_diy, tab = DIYTabs.DIY),
        ModuleNewsEntry("screenshots-pause-1", R.string.modules_news_screenshots, featureId = ModuleRegistry.SCREENSHOTS),
        ModuleNewsEntry("watch-notifications-pause-1", R.string.modules_news_notifications, featureId = ModuleRegistry.NOTIFICATIONS),
        ModuleNewsEntry("watch-calls-pause-1", R.string.modules_news_calls, featureId = ModuleRegistry.CALLS),
        ModuleNewsEntry("beta4-brief", R.string.modules_news_beta4_brief, featureId = ISLAND_BRIEF_FEATURE_ID, source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("beta4-island-timer-and-devices", R.string.modules_news_beta4_island, featureId = "Island", source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("beta4-media-chip", R.string.modules_news_beta4_media_chip, featureId = "Media chip", source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23-fork-display-rules", R.string.modules_news_23_rules, featureId = ISLAND_BEHAVIOR_FEATURE_ID),
        ModuleNewsEntry("23-fork-notification-panel", R.string.modules_news_23_notification_panel, featureId = ISLAND_NOTIFICATIONS_FEATURE_ID),
        ModuleNewsEntry("23-upstream-timer-stacks", R.string.modules_news_23_timers, featureId = "Island", source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23-upstream-brief-live-cards", R.string.modules_news_23_brief, featureId = ISLAND_BRIEF_FEATURE_ID, source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23.1-panel-gestures", R.string.island_notif_hub_panel_desc, featureId = ISLAND_NOTIFICATIONS_FEATURE_ID),
        ModuleNewsEntry("23.1-shade", R.string.news_231_shade_body, featureId = ISLAND_NOTIFICATIONS_FEATURE_ID, source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23.1-preview", R.string.news_231_preview_body, featureId = ISLAND_BEHAVIOR_FEATURE_ID, source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23.1-snippets", R.string.news_231_snippets_body, featureId = "Text Snippets", source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23.2-rules-arrivals", R.string.news_232_rules_body, featureId = ISLAND_BEHAVIOR_FEATURE_ID),
        ModuleNewsEntry("23.2-panel-gestures", R.string.news_232_panel_body, featureId = ISLAND_NOTIFICATIONS_FEATURE_ID),
        ModuleNewsEntry("23.2-system-animation-speed", R.string.news_232_motion_body, featureId = ISLAND_VISUALS_FEATURE_ID, source = ModuleNewsSource.UPSTREAM),
        ModuleNewsEntry("23.2-display-defaults", R.string.news_232_defaults_body, featureId = ISLAND_BEHAVIOR_FEATURE_ID),
        ModuleNewsEntry("23.2-active-notifications", R.string.news_232_notifications_body, featureId = ISLAND_NOTIFICATIONS_FEATURE_ID),
        ModuleNewsEntry("23.2-daily-overview", R.string.news_232_brief_body, featureId = ISLAND_BRIEF_FEATURE_ID),
        ModuleNewsEntry("23.2-playback-indicator", R.string.news_232_music_body, featureId = "Media chip"),
        ModuleNewsEntry("23.2-island-layout", R.string.news_232_layout_body, featureId = "Island", source = ModuleNewsSource.UPSTREAM),
    )

    fun unread(read: Set<String>, catalog: List<ModuleNewsEntry> = entries): List<ModuleNewsEntry> =
        catalog.filterNot { it.id in read }

    fun acknowledge(read: Set<String>, shown: Collection<ModuleNewsEntry>): Set<String> =
        read + shown.map { it.id }

    private fun prefs(context: Context) =
        context.getSharedPreferences(ModulePreferences.PREFS, Context.MODE_PRIVATE)

    fun read(context: Context): Set<String> =
        prefs(context).getStringSet(KEY, emptySet()).orEmpty().toSet()

    fun markRead(context: Context, shown: Collection<ModuleNewsEntry>): Set<String> {
        val updated = acknowledge(read(context), shown)
        prefs(context).edit().putStringSet(KEY, updated).apply()
        return updated
    }
}

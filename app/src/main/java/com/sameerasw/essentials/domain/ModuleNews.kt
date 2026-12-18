package com.sameerasw.essentials.domain

import android.content.Context
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.features.display.ISLAND_BRIEF_FEATURE_ID

/** Append-only, user-visible change IDs. Never reuse an ID or tie it to the APK build number. */
internal data class ModuleNewsEntry(
    val id: String,
    val description: Int,
    val featureId: String? = null,
    val tab: DIYTabs? = null,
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
        ModuleNewsEntry("screenshots-pause-1", R.string.modules_screenshots, featureId = ModuleRegistry.SCREENSHOTS),
        ModuleNewsEntry("watch-notifications-pause-1", R.string.modules_notifications, featureId = ModuleRegistry.NOTIFICATIONS),
        ModuleNewsEntry("watch-calls-pause-1", R.string.modules_calls, featureId = ModuleRegistry.CALLS),
        ModuleNewsEntry("beta4-brief", R.string.modules_news_beta4_brief, featureId = ISLAND_BRIEF_FEATURE_ID),
        ModuleNewsEntry("beta4-island-timer-and-devices", R.string.modules_news_beta4_island, featureId = "Island"),
        ModuleNewsEntry("beta4-media-chip", R.string.modules_news_beta4_media_chip, featureId = "Media chip"),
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

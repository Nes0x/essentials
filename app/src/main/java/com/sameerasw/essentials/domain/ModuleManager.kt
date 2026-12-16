package com.sameerasw.essentials.domain

import android.content.Context
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.services.CalendarSyncManager
import com.sameerasw.essentials.services.DailyWallpaperWorker
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.essentials.utils.ScreenshotCleaner
import com.sameerasw.essentials.utils.ScreenshotCleanupNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persist stable feature IDs only. Parent exclusions never overwrite a child's own choice. */
object ModuleRegistry {
    const val POCKET = "Pocket mode"
    const val CALENDAR = "Calendar Sync"
    const val WALLPAPER = "Daily Wallpaper"
    const val WATCH = "Watch"
    const val WIFI = "Stay on weak Wi-Fi"
    const val BATTERIES = "Batteries"
    const val STATUS = "Statusbar icons"
    const val SCREENSHOTS = "Screenshots"
    const val NOTIFICATIONS = "Notification Sync"
    const val CALLS = "Call Sync"
    const val WATCH_SOUND = "Sync sound mode"
    const val WATCH_TRAVEL = "Sync location reached status"

    val effects = mapOf(
        STATUS to R.string.modules_status,
        BATTERIES to R.string.modules_battery,
        WATCH to R.string.modules_watch_note,
        WIFI to R.string.modules_wifi,
        POCKET to R.string.modules_pocket,
        CALENDAR to R.string.modules_calendar,
        WALLPAPER to R.string.modules_wallpaper_note,
        SCREENSHOTS to R.string.modules_screenshots,
        NOTIFICATIONS to R.string.modules_notifications,
        CALLS to R.string.modules_calls,
        WATCH_SOUND to R.string.modules_sound,
        WATCH_TRAVEL to R.string.modules_travel,
    )
    val managed get() = effects.keys
    val features by lazy { FeatureRegistry.ALL_FEATURES.associateBy { it.id } }
    // Resource integers can change between builds. Keep stable category keys in preferences.
    private val categories by lazy {
        mapOf(
            R.string.cat_connectivity to "@connectivity",
            R.string.cat_display to "@display",
            R.string.cat_interaction to "@interaction",
            R.string.cat_interface to "@interface",
            R.string.cat_protection to "@protection",
            R.string.cat_system to "@system",
            R.string.cat_tools to "@tools",
        )
    }

    fun categoryKey(category: Int) = categories[category]
    fun profile(saved: Set<String>, exclusions: Set<String>) =
        (saved - features.keys - categories.values.toSet()) + exclusions

    private val parents by lazy {
        features.mapValues { (_, feature) ->
            val category = if (feature.id == "Freeze") null else categoryKey(feature.category)
            listOfNotNull(feature.parentFeatureId, feature.searchTargetFeatureId, category).toSet()
        }
    }

    // Keep each entry in its original category, even for cross-category dependencies.
    data class Row(val id: String, val depth: Int)

    val groups by lazy {
        features.values.filter { it.id != "Freeze" }.groupBy { it.category }.mapValues { (_, entries) ->
            val ids = entries.map { it.id }.toSet()
            val nested = ids.groupBy { id -> parents.getValue(id).firstOrNull { it in ids } }
            val rows = mutableListOf<Row>()
            val visited = mutableSetOf<String>()
            fun append(id: String, depth: Int) {
                if (!visited.add(id)) return
                rows.add(Row(id, depth))
                nested[id].orEmpty().forEach { append(it, depth + 1) }
            }
            nested[null].orEmpty().forEach { append(it, 0) }
            ids.forEach { append(it, 0) } // Keep cyclic entries reachable.
            rows
        }
    }

    // A menu group such as Display can also pause a managed descendant.
    val affectsBackground by lazy { closure(managed, parents) }

    fun blockedBy(id: String, disabled: Set<String>): List<Int> =
        closure(setOf(id), parents).filter { it != id && it in disabled }.mapNotNull { key ->
            features[key]?.title ?: categories.entries.firstOrNull { it.value == key }?.key
        }

    data class Impact(val removed: Set<String>, val restored: Set<String>) {
        val paused = removed.intersect(managed)
    }

    fun impact(saved: Set<String>, selection: Set<String>): Impact {
        val before = unavailable(saved)
        val after = unavailable(selection)
        return Impact((after - before) - "Freeze", (before - after) - "Freeze")
    }

    private fun closure(ids: Set<String>, edges: Map<String, Set<String>>): Set<String> {
        val result = ids.toMutableSet()
        val pending = ArrayDeque(ids)
        while (pending.isNotEmpty()) {
            edges[pending.removeFirst()]?.forEach { if (result.add(it)) pending.addLast(it) }
        }
        return result
    }

    private val children by lazy {
        parents.flatMap { (child, dependencies) -> dependencies.map { it to child } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    }

    fun unavailable(disabled: Set<String>) = if (disabled.isEmpty()) emptySet() else closure(disabled, children).intersect(features.keys)

    // Pins for hidden or temporarily unknown features keep their slots across app updates.
    fun reorderPins(saved: List<String>, visibleOrder: List<String>): List<String> {
        val visible = visibleOrder.iterator()
        return saved.map { if (it in visibleOrder) visible.next() else it }
    }

    fun change(disabled: Set<String>, ids: Set<String>, enabled: Boolean) =
        if (enabled) disabled - closure(ids, parents) else disabled + ids
}

object ModuleManager {
    private const val KEY = "disabled_features"
    private val state = MutableStateFlow<Set<String>>(emptySet())
    val unavailable = state.asStateFlow()
    private val exclusions = MutableStateFlow<Set<String>>(emptySet())
    val disabled = exclusions.asStateFlow()

    private const val SCREENSHOTS_SINCE = "screenshots_since"
    fun screenshotsSince(context: Context) = prefs(context).getLong(SCREENSHOTS_SINCE, 0L)

    private fun prefs(context: Context) = context.getSharedPreferences(ModulePreferences.PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        ModulePreferences.init(context)
        exclusions.value = prefs(context).getStringSet(KEY, emptySet()).orEmpty().toSet()
        refreshVisibility()
    }

    private fun unavailableFor(selection: Set<String>) = ModuleRegistry.unavailable(
        if (DIYTabs.FREEZE in ModulePreferences.disabledTabs.value) selection + "Freeze" else selection,
    )

    internal fun refreshVisibility() {
        state.value = unavailableFor(disabled.value)
    }

    fun available(id: String) = id !in state.value

    fun applySelection(context: Context, selection: Set<String>) {
        if (selection == disabled.value) return
        val previous = state.value
        val next = unavailableFor(selection)
        val editor = prefs(context).edit().putStringSet(KEY, selection)
        if (ModuleRegistry.SCREENSHOTS in previous && ModuleRegistry.SCREENSHOTS !in next) {
            // The first scan normally looks back six hours. Never clean images from the pause.
            editor.putLong(SCREENSHOTS_SINCE, System.currentTimeMillis() / 1000 + 1)
        }
        editor.apply()
        exclusions.value = selection
        state.value = next
        val app = context.applicationContext
        if (next == previous) return
        fun changed(id: String) = (id in previous) != (id in next)
        if (changed(ModuleRegistry.BATTERIES)) {
            com.sameerasw.essentials.utils.ServiceUtils.refreshBatteryNotification(app)
        }
        if (changed(ModuleRegistry.STATUS) || changed(ModuleRegistry.SCREENSHOTS)) {
            ScreenOffAccessibilityService.instance?.refreshOptionalHandlers()
        }
        if (changed(ModuleRegistry.SCREENSHOTS) && ModuleRegistry.SCREENSHOTS in next) {
            ScreenshotCleaner.cancelAll(app, ScreenshotCleaner.TAG_AUTO_CLEAN)
            ScreenshotCleaner.cancelAll(app, ScreenshotCleaner.TAG_SHARED)
            ScreenshotCleanupNotifier.dismissPending(app)
        }
        if (changed(ModuleRegistry.WATCH)) {
            DeviceInfoSyncManager.reconcile(app)
        } else if (changed(ModuleRegistry.WATCH_SOUND) || changed(ModuleRegistry.WATCH_TRAVEL)) {
            DeviceInfoSyncManager.forceSync(app)
        }
        if (changed(ModuleRegistry.WIFI)) com.sameerasw.essentials.utils.network.WeakWifiKeeper.refresh()
        if (changed(ModuleRegistry.POCKET)) ScreenOffAccessibilityService.instance?.refreshPocketModule()
        if (changed(ModuleRegistry.CALENDAR)) CalendarSyncManager.reconcile(app)
        if (changed(ModuleRegistry.WALLPAPER)) DailyWallpaperWorker.reconcile(app)
        refreshFavorites(app)
    }

    internal fun refreshFavorites(app: Context) {
        app.sendBroadcast(android.content.Intent("com.sameerasw.essentials.action.FAVORITES_WIDGET_UPDATE").setPackage(app.packageName))
        runCatching { com.sameerasw.essentials.utils.ShortcutUtil.updateLauncherDynamicShortcuts(app) }
            .onFailure { android.util.Log.w("ModuleManager", "Unable to update shortcuts", it) }
    }
}

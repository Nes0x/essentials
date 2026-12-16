package com.sameerasw.essentials.ui.core.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.ModuleManager
import com.sameerasw.essentials.domain.ModuleRegistry
import com.sameerasw.essentials.services.CalendarSyncManager
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.services.automation.AutomationManager
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.network.WeakWifiKeeper
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlinx.coroutines.delay

@Composable
internal fun ModuleCatalog(viewModel: MainViewModel) {
    val context = LocalContext.current
    val hidden by ModuleManager.unavailable.collectAsState()
    val groups = remember {
        // Freeze is owned by the independent tab preference from the original module screen.
        ModuleRegistry.features.values.filter { it.id != "Freeze" }.groupBy { it.category }
    }
    var expanded by remember { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf<Set<String>?>(null) }
    var diagnostics by remember { mutableStateOf(false) }

    fun select(ids: Set<String>, enabled: Boolean) {
        pending = ModuleRegistry.change(ModuleManager.disabled, ids, enabled)
    }

    TextButton(onClick = { diagnostics = true }) { Text(stringResource(R.string.modules_diagnostics)) }
    if (diagnostics) ActivityDialog { diagnostics = false }

    Text(stringResource(R.string.modules_profiles), style = MaterialTheme.typography.titleMedium)
    val profiles = listOf(
        R.string.modules_all to emptySet(),
        R.string.modules_phone to setOf(ModuleRegistry.WATCH),
        R.string.modules_light to ModuleRegistry.managed,
    )
    profiles.forEach { (label, exclusions) ->
        TextButton(onClick = { pending = ModuleRegistry.profile(ModuleManager.disabled, exclusions) }) {
            Text(stringResource(label))
        }
    }

    Text(stringResource(R.string.modules_features), style = MaterialTheme.typography.titleMedium)
    groups.forEach { (category, features) ->
        val key = ModuleRegistry.categoryKey(category)
        val count = features.count { it.id !in hidden }
        RoundedCardContainer {
            IconToggleItem(
                iconRes = features.first().iconRes,
                title = stringResource(category),
                description = stringResource(R.string.modules_expand, count, features.size),
                isChecked = if (key == null) count > 0 else key !in ModuleManager.disabled,
                onCheckedChange = { select(if (key == null) features.map { it.id }.toSet() else setOf(key), it) },
                onClick = { expanded = if (expanded == category) null else category },
            )
            if (expanded == category) {
                features.forEach { feature ->
                    IconToggleItem(
                        iconRes = feature.iconRes,
                        title = stringResource(feature.title),
                        description = stringResource(
                            if (feature.id in ModuleRegistry.managed) R.string.modules_managed else R.string.modules_menu_only,
                        ),
                        isChecked = feature.id !in hidden,
                        onCheckedChange = { select(setOf(feature.id), it) },
                    )
                }
            }
        }
    }

    pending?.let { selection ->
        val next = ModuleRegistry.unavailable(selection)
        val removed = (next - hidden) - "Freeze"
        val restored = (hidden - next) - "Freeze"
        val paused = removed.intersect(ModuleRegistry.managed)
        val active = removed.filter { id ->
            val feature = ModuleRegistry.features.getValue(id)
            when (id) {
                ModuleRegistry.BATTERIES -> viewModel.isBatteryNotificationEnabled.value
                ModuleRegistry.WALLPAPER -> viewModel.isDailyWallpaperAutoUpdateEnabled.value
                ModuleRegistry.WATCH -> DeviceInfoSyncManager.isInitialized
                else -> feature.showToggle && feature.isEnabled(viewModel)
            }
        }
        fun names(ids: Collection<String>) = ids.joinToString { context.getString(ModuleRegistry.features.getValue(it).title) }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.modules_changes)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (paused.isNotEmpty()) {
                        Text(stringResource(R.string.modules_impact, removed.size, names(paused)))
                        if (ModuleRegistry.WATCH in paused || ModuleRegistry.CALENDAR in paused) {
                            Text(stringResource(R.string.modules_watch_note))
                        }
                        if (ModuleRegistry.WALLPAPER in paused) {
                            Text(stringResource(R.string.modules_wallpaper_note))
                        }
                    } else if (removed.isNotEmpty()) {
                        Text(stringResource(R.string.modules_hide_only, removed.size))
                    }
                    if (active.isNotEmpty()) Text(stringResource(R.string.modules_active, names(active)))
                    if (restored.isNotEmpty()) Text(stringResource(R.string.modules_restore, names(restored)))
                    if (removed.isEmpty() && restored.isEmpty()) Text(stringResource(R.string.modules_intro))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ModuleManager.applySelection(context, selection)
                    pending = null
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun ActivityDialog(close: () -> Unit) {
    val running by AutomationManager.runningModules.collectAsState()
    var listeners by remember { mutableStateOf<Map<Int, Boolean>>(emptyMap()) }
    LaunchedEffect(Unit) {
        while (true) {
            listeners = mapOf(
                R.string.feat_batteries_title to com.sameerasw.essentials.services.BatteryNotificationService.running,
                R.string.feat_statusbar_icons_title to (ScreenOffAccessibilityService.instance?.statusListenersActive == true),
                R.string.feat_screenshots_title to (ScreenOffAccessibilityService.instance?.screenshotObserverActive == true),
                R.string.feat_watch_title to DeviceInfoSyncManager.isInitialized,
                R.string.feat_calendar_sync_title to CalendarSyncManager.subscribed,
                R.string.feat_stay_on_weak_wifi_title to WeakWifiKeeper.subscribed,
                R.string.feat_pocket_mode_title to (ScreenOffAccessibilityService.instance?.pocketSensorsActive == true),
            )
            delay(1000)
        }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.modules_diagnostics)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.modules_engine, running.size))
                listeners.forEach { (label, active) ->
                    val status = if (active) R.string.modules_listening else R.string.modules_idle
                    Text(stringResource(label) + " · " + stringResource(status))
                }
                Text(stringResource(R.string.modules_work), style = MaterialTheme.typography.titleMedium)
                WorkStatus(R.string.feat_calendar_sync_title, "calendar_sync_work")
                WorkStatus(R.string.feat_daily_wallpaper_title, "daily_wallpaper_check_work")
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(android.R.string.ok)) } },
    )
}

@Composable
private fun WorkStatus(label: Int, name: String) {
    val context = LocalContext.current
    val work = remember(name) { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(name) }
    val jobs by work.collectAsState(initial = emptyList())
    val status = when {
        jobs.any { it.state == WorkInfo.State.RUNNING } -> R.string.modules_working
        jobs.any { !it.state.isFinished } -> R.string.modules_queued
        else -> R.string.modules_idle
    }
    Text(stringResource(label) + " · " + stringResource(status))
}

package com.sameerasw.essentials.ui.core.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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

private enum class FeatureProfile(val title: Int, val icon: Int, val exclusions: Set<String>) {
    ALL(R.string.modules_all, R.drawable.rounded_apps_24, emptySet()),
    PHONE(R.string.modules_phone, R.drawable.rounded_phone_android_24, setOf(ModuleRegistry.WATCH)),
    LIGHT(R.string.modules_light, R.drawable.rounded_settings_heart_24, ModuleRegistry.managed),
}

private fun categoryIcon(category: Int) = when (category) {
    R.string.cat_connectivity -> R.drawable.rounded_android_wifi_3_bar_24
    R.string.cat_display -> R.drawable.rounded_monitor_24
    R.string.cat_interaction -> R.drawable.rounded_touch_app_24
    R.string.cat_interface -> R.drawable.rounded_widgets_24
    R.string.cat_protection -> R.drawable.rounded_shield_24
    R.string.cat_system -> R.drawable.rounded_settings_24
    else -> R.drawable.rounded_build_24
}

@Composable
internal fun ModuleCatalog(unreadFeatures: Set<String>, disabledOnly: Boolean) {
    val context = LocalContext.current
    val disabled by ModuleManager.disabled.collectAsState()
    val hidden by ModuleManager.unavailable.collectAsState()
    var expanded by rememberSaveable { mutableStateOf<Int?>(null) }
    var pending by remember(disabled) { mutableStateOf<Set<String>?>(null) }
    var profilesOpen by rememberSaveable { mutableStateOf(false) }
    val current = FeatureProfile.entries.find { ModuleRegistry.profile(disabled, it.exclusions) == disabled }

    fun select(ids: Set<String>, enabled: Boolean) {
        val selection = ModuleRegistry.change(disabled, ids, enabled)
        val impact = ModuleRegistry.impact(disabled, selection)
        if (impact.removed.isEmpty() && impact.restored.all { it in ids && it !in ModuleRegistry.managed }) {
            ModuleManager.applySelection(context, selection)
        } else {
            pending = selection
        }
    }

    if (!disabledOnly) RoundedCardContainer {
        IconToggleItem(
            leadingIcon = { ModuleIcon(current?.icon ?: R.drawable.rounded_checklist_24) },
            title = stringResource(R.string.modules_profiles),
            description = stringResource(current?.title ?: R.string.modules_custom),
            showToggle = false,
            onClick = { profilesOpen = !profilesOpen },
            trailingContent = { ModuleChevron(profilesOpen) },
        )
        if (profilesOpen) {
            Text(stringResource(R.string.modules_profile_note), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            FeatureProfile.entries.forEach { profile ->
                IconToggleItem(
                    leadingIcon = { ModuleIcon(profile.icon, 36.dp, 23.dp, accent = profile == current) },
                    title = stringResource(profile.title),
                    showToggle = false,
                    enabled = profile != current,
                    onClick = {
                        pending = ModuleRegistry.profile(disabled, profile.exclusions)
                        profilesOpen = false
                    },
                )
            }
        }
    }

    if (!disabledOnly || hidden.any { it != "Freeze" }) {
        ModuleSectionTitle(stringResource(R.string.modules_features))
    }
    ModuleRegistry.groups.forEach { (category, rows) ->
        val key = ModuleRegistry.categoryKey(category)
        val count = rows.count { it.id !in hidden }
        if (disabledOnly && count == rows.size && key !in disabled) return@forEach
        val open = disabledOnly || expanded == category
        RoundedCardContainer {
            IconToggleItem(
                leadingIcon = { ModuleIcon(categoryIcon(category), accent = count > 0) },
                title = stringResource(category),
                description = stringResource(R.string.modules_expand, count, rows.size) +
                    if (rows.any { it.id in unreadFeatures }) " · " + stringResource(R.string.modules_news_label) else "",
                isChecked = if (key == null) count > 0 else key !in disabled,
                onCheckedChange = { select(if (key == null) rows.map { it.id }.toSet() else setOf(key), it) },
                onClick = if (disabledOnly) null else ({ expanded = if (open) null else category }),
                trailingContent = if (disabledOnly) null else ({ ModuleChevron(open) }),
            )
            if (open) {
                rows.filter { !disabledOnly || it.id in hidden }.forEach { (id, depth) ->
                    val feature = ModuleRegistry.features.getValue(id)
                    val blockers = ModuleRegistry.blockedBy(id, disabled)
                    IconToggleItem(
                        modifier = Modifier.padding(start = (6 + 8 * depth.coerceAtMost(2)).dp),
                        leadingIcon = { ModuleIcon(feature.iconRes, 36.dp, 23.dp, accent = id !in hidden) },
                        title = stringResource(feature.title) +
                            if (id in unreadFeatures) " · " + stringResource(R.string.modules_news_label) else "",
                        infoWarning = blockers.isNotEmpty(),
                        description = stringResource(feature.description),
                        infoText = if (blockers.isNotEmpty()) {
                            stringResource(R.string.modules_requires, blockers.joinToString { context.getString(it) })
                        } else null,
                        isChecked = id !in hidden,
                        onCheckedChange = { select(setOf(id), it) },
                    )
                }
            }
        }
    }

    pending?.let { ModuleConfirmation(it) { pending = null } }
}

// Use FeatureCard's existing long-press slot. Keep the dialog outside the dismissed popup.
@Composable
internal fun moduleMenu(
    viewModel: MainViewModel,
    id: String? = null,
    tab: DIYTabs? = null,
): (@Composable (() -> Unit) -> Unit)? {
    val section = if (id == "Freeze") DIYTabs.FREEZE else tab
    if (section == null && id !in ModuleRegistry.features) return null
    var pending by remember(id, section) { mutableStateOf(false) }
    if (pending) {
        if (section != null) TabConfirmation(viewModel, section) { pending = false }
        else {
            val disabled by ModuleManager.disabled.collectAsState()
            ModuleConfirmation(disabled + checkNotNull(id)) { pending = false }
        }
    }
    return { dismiss ->
        val pauses = section == DIYTabs.DIY || (id != null && id in ModuleRegistry.affectsBackground &&
            ModuleRegistry.impact(ModuleManager.disabled.value, ModuleManager.disabled.value + id).paused.isNotEmpty())
        SegmentedDropdownMenuItem(
            text = {
                Text(stringResource(when {
                    pauses -> R.string.modules_pause
                    section != null -> R.string.modules_hide
                    else -> R.string.modules_hide_feature
                }))
            },
            leadingIcon = {
                ModuleIcon(
                    if (pauses) R.drawable.rounded_pause_24 else R.drawable.rounded_visibility_off_24,
                    size = 40.dp,
                    glyph = 27.dp,
                    accent = pauses,
                )
            },
            onClick = {
                dismiss()
                pending = true
            },
        )
    }
}

@Composable
internal fun ModuleChevron(expanded: Boolean) {
    Icon(
        painterResource(if (expanded) R.drawable.ic_chevron_up_bold_24 else R.drawable.ic_chevron_down_bold_24),
        contentDescription = stringResource(if (expanded) R.string.action_collapse else R.string.action_expand),
        modifier = Modifier.size(18.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ModuleConfirmation(selection: Set<String>, close: () -> Unit) {
    val context = LocalContext.current
    val disabled by ModuleManager.disabled.collectAsState()
    val impact = remember(disabled, selection) { ModuleRegistry.impact(disabled, selection) }
    val (removed, restored) = impact
    val paused = impact.paused
    var detailsOpen by rememberSaveable { mutableStateOf(false) }
    fun names(ids: Collection<String>) =
        ids.joinToString(", ") { context.getString(ModuleRegistry.features.getValue(it).title) }
    val action = when {
        removed.isNotEmpty() && restored.isNotEmpty() -> R.string.btn_apply
        paused.isNotEmpty() -> R.string.modules_pause
        removed.isNotEmpty() -> R.string.modules_hide_feature
        restored.isNotEmpty() -> R.string.modules_restore_action
        else -> R.string.btn_apply
    }
    AlertDialog(
        onDismissRequest = close,
        icon = {
            ModuleIcon(when {
                paused.isNotEmpty() -> R.drawable.rounded_pause_24
                removed.isNotEmpty() -> R.drawable.rounded_visibility_off_24
                restored.isNotEmpty() -> R.drawable.rounded_visibility_24
                else -> R.drawable.rounded_checklist_24
            })
        },
        title = { Text(stringResource(R.string.modules_changes)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (removed.isNotEmpty()) {
                    if (paused.isNotEmpty()) {
                        ModuleDetailBlock(
                            R.drawable.rounded_pause_24,
                            stringResource(R.string.modules_paused_heading),
                            accent = true,
                        ) {
                            paused.forEach { id ->
                                Text(stringResource(ModuleRegistry.features.getValue(id).title), style = MaterialTheme.typography.labelLarge)
                                ModuleDetailText(stringResource(ModuleRegistry.effects.getValue(id)))
                            }
                        }
                    }
                    ModuleDetailBlock(R.drawable.rounded_visibility_off_24, stringResource(R.string.modules_removed)) {
                        ModuleDetailText(names(removed))
                    }
                    ModuleDetailText(stringResource(if (paused.isEmpty()) R.string.modules_hide_only else R.string.modules_kept))
                    val settings = removed.associateWith { id ->
                        ModuleRegistry.features.getValue(id).searchableSettings.map { context.getString(it.title) }.distinct()
                    }.filterValues { it.isNotEmpty() }
                    if (settings.isNotEmpty()) {
                        TextButton(onClick = { detailsOpen = !detailsOpen }) {
                            Text(stringResource(if (detailsOpen) R.string.action_collapse else R.string.modules_affected_settings))
                        }
                        if (detailsOpen) {
                            settings.forEach { (id, titles) ->
                                Text(names(listOf(id)), style = MaterialTheme.typography.labelLarge)
                                ModuleDetailText(titles.joinToString(", "))
                            }
                        }
                    }
                }
                if (restored.isNotEmpty()) {
                    ModuleDetailBlock(R.drawable.rounded_visibility_24, stringResource(R.string.modules_restore_action)) {
                        Text(names(restored), style = MaterialTheme.typography.labelLarge)
                        ModuleDetailText(stringResource(R.string.modules_restore))
                    }
                }
                if (removed.isEmpty() && restored.isEmpty()) ModuleDetailText(stringResource(R.string.modules_unchanged))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                ModuleManager.applySelection(context, selection)
                close()
            }) { Text(stringResource(action)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
internal fun ModuleDiagnostics() {
    var open by rememberSaveable { mutableStateOf(false) }
    RoundedCardContainer {
        IconToggleItem(
            leadingIcon = { ModuleIcon(R.drawable.rounded_monitor_heart_24, accent = false) },
            title = stringResource(R.string.modules_diagnostics),
            showToggle = false,
            onClick = { open = true },
        )
    }
    if (open) ActivityDialog { open = false }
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
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

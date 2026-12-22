package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.island.remote.ProviderDiscovery
import com.sameerasw.essentials.island.remote.ProviderTrustStore
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.features.display.sheets.IslandPrefToggle
import com.sameerasw.essentials.ui.features.display.sheets.IslandVisibilityOptions
import com.sameerasw.essentials.ui.modifiers.LocalHighlightSetting
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun IslandRuleSourceList(
    onBack: () -> Unit,
    onOpenSource: (String) -> Unit,
    settings: SettingsRepository = rememberRuleSettings(),
) {
    val context = LocalContext.current
    val view = LocalView.current
    val resources = context.resources
    val labels = IslandRuleLabels(resources).groups
    val builtIn = (IslandPriorityEntries.all.map { it.id } + listOf("calls", "brief"))
        .mapNotNull { id -> labels[id]?.let { id to it } }
    val providers by produceState<List<Pair<String, String>>?>(null, context, settings) {
        value = withContext(Dispatchers.IO) {
            val trust = ProviderTrustStore(settings)
            ProviderDiscovery.query(context).filter { trust.isEnabled(it.packageName) }
                .map { IslandPriorityEntries.providerId(it.packageName) to it.label }
        }
    }
    val sources = remember(builtIn, providers) {
        (builtIn + providers.orEmpty()).distinctBy { it.first }.sortedBy { it.second.lowercase() }
    }
    val listState = rememberLazyListState()
    var bulkOpen by rememberSaveable { mutableStateOf(false) }
    if (bulkOpen && providers != null) {
        IslandSourceBulkEditor(sources.map { it.first }, settings, onClose = { bulkOpen = false })
        return
    }
    RulePage(R.string.island_rule_sources_title, onBack) {
        Text(stringResource(R.string.island_rule_sources_summary), style = MaterialTheme.typography.bodyMedium)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                RoundedCardContainer {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_checklist_24,
                        title = stringResource(R.string.island_source_bulk_title),
                        showToggle = false,
                        enabled = providers != null,
                        onClick = {
                            if (providers != null) {
                                HapticUtil.performVirtualKeyHaptic(view)
                                bulkOpen = true
                            }
                        },
                    )
                }
            }
            items(sources, key = { it.first }) { (id, label) ->
                val providerIcon = if (IslandPriorityEntries.isProvider(id)) ProviderAppIcon(IslandPriorityEntries.providerPackage(id)) else null
                RoundedCardContainer {
                    IconToggleItem(
                        iconRes = if (providerIcon == null) islandSourceIcon(id) else 0,
                        leadingIcon = providerIcon,
                        title = label,
                        showToggle = false,
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onOpenSource(id)
                        },
                    )
                }
            }
        }
    }
}

internal fun islandSourceIcon(entryId: String): Int = when (entryId) {
    "alarm" -> R.drawable.rounded_alarm_24
    "battery" -> R.drawable.rounded_battery_android_0_24
    "brief" -> R.drawable.rounded_widgets_24
    "caffeinate" -> R.drawable.rounded_coffee_24
    "calendar" -> R.drawable.rounded_calendar_today_24
    "calls" -> R.drawable.rounded_call_24
    "conscious_gate" -> R.drawable.rounded_pause_24
    "device_state" -> R.drawable.rounded_lock_24
    "devices" -> R.drawable.rounded_bluetooth_24
    "flashlight" -> R.drawable.rounded_flashlight_on_24
    "hotspot" -> R.drawable.rounded_wifi_tethering_24
    "live_updates" -> R.drawable.rounded_downloading_24
    "media" -> R.drawable.rounded_motion_play_24
    "navigation" -> R.drawable.rounded_navigation_24
    "network" -> R.drawable.rounded_android_wifi_3_bar_24
    "notifications" -> R.drawable.rounded_notifications_unread_24
    "sound_mode" -> R.drawable.rounded_volume_up_24
    "starlink" -> R.drawable.ic_starlink_24
    "time" -> R.drawable.rounded_schedule_24
    "timer" -> R.drawable.rounded_timer_24
    "travel" -> R.drawable.rounded_map_24
    else -> R.drawable.rounded_apps_24
}

@Composable
internal fun IslandRuleSourceScreen(entryId: String, onBack: () -> Unit, highlightSetting: String? = null) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    val provider = entryId.takeIf(IslandPriorityEntries::isProvider)?.let(IslandPriorityEntries::providerPackage)
    val label = if (provider == null) IslandRuleLabels(context.resources).groups[entryId] ?: entryId
        else remember(context, provider) { ProviderDiscovery.find(context, provider)?.label ?: provider }
    val visibleStarlink = entryId == "starlink" && settings.getBoolean(SettingsRepository.KEY_ISLAND_STARLINK_COMPACT, true)
    RulePage(R.string.island_rule_sources_title, onBack) {
        Text(label, style = MaterialTheme.typography.titleLarge)
        CompositionLocalProvider(LocalHighlightSetting provides highlightSetting) {
            key(entryId) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        IslandVisibilityOptions(
                            entryId = entryId,
                            showChip = provider == null && entryId !in setOf("time", "starlink", "brief"),
                            showBriefOnly = entryId != "brief",
                            lockTitleRes = if (entryId == "brief") R.string.island_available_when_title else R.string.island_lock_mode_title,
                        )
                    }
                    if (provider != null) {
                        item { ProviderChipSetting(provider, settings) }
                    } else if (entryId == "time" || visibleStarlink ||
                        (entryId == "starlink" && highlightSetting == STARLINK_CHIP_HIGHLIGHT)
                    ) {
                        item {
                            val time = entryId == "time"
                            val key = if (time) SettingsRepository.KEY_ISLAND_TIME_CHIP else SettingsRepository.KEY_ISLAND_STARLINK_CHIP
                            RoundedCardContainer {
                                IslandPrefToggle(
                                    settingKey = key,
                                    iconRes = R.drawable.rounded_palette_24,
                                    title = stringResource(R.string.island_time_chip_title),
                                    enabled = time || visibleStarlink,
                                    modifier = Modifier.highlight(if (time) TIME_CHIP_HIGHLIGHT else STARLINK_CHIP_HIGHLIGHT),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal const val TIME_CHIP_HIGHLIGHT = "island_time_options_island_time_chip_title"
internal const val STARLINK_CHIP_HIGHLIGHT = "island_starlink_options_island_time_chip_title"

@Composable
private fun ProviderChipSetting(packageName: String, settings: SettingsRepository) {
    val view = LocalView.current
    val store = remember(settings) { ProviderTrustStore(settings) }
    var chip by remember(packageName, store) { mutableStateOf(packageName in store.chipped()) }
    RoundedCardContainer {
        IconToggleItem(
            iconRes = R.drawable.rounded_palette_24,
            title = stringResource(R.string.island_provider_chip_title),
            isChecked = chip,
            onCheckedChange = {
                HapticUtil.performVirtualKeyHaptic(view)
                chip = it
                store.setChip(packageName, it)
            },
            modifier = Modifier.highlight("island_app_options_island_provider_chip_title"),
        )
    }
}

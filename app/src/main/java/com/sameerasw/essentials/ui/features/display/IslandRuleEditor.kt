package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun IslandRuleEditor(settings: SettingsRepository, hiding: IslandHiding, modifier: Modifier = Modifier) {
    var rules by remember { mutableStateOf(DisplayRule.read(settings.getString(SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1))) }
    val policy = remember(rules) { IslandDisplayPolicy(rules) }
    var checking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DisplayRule?>(null) }
    var creating by remember { mutableStateOf(false) }
    val pm = LocalContext.current.packageManager
    val apps by produceState<Map<String, String>>(emptyMap(), pm) {
        value = withContext(Dispatchers.IO) {
            pm.getInstalledApplications(0).map { app ->
                app.packageName to runCatching { app.loadLabel(pm).toString() }.getOrDefault(app.packageName)
            }.sortedBy { it.second.lowercase() }.toMap()
        }
    }
    val groups = mapOf(
        "" to stringResource(R.string.island_rule_whole),
        "brief" to stringResource(R.string.island_brief_title),
        "remote_providers" to stringResource(R.string.island_rule_remote),
        "calls" to stringResource(R.string.island_show_calls_title),
        "live_updates" to stringResource(R.string.island_progress_notifications_title),
        "notifications" to stringResource(R.string.island_section_notifications),
        "time" to stringResource(R.string.island_show_time_title),
        "battery" to stringResource(R.string.island_show_battery_title),
        "flashlight" to stringResource(R.string.feat_flashlight_title),
        "timer" to stringResource(R.string.island_show_timers_title),
        "media" to stringResource(R.string.duo_show_media_title),
        "conscious_gate" to stringResource(R.string.feat_conscious_gate_title),
        "caffeinate" to stringResource(R.string.feat_caffeinate_title),
        "travel" to stringResource(R.string.feat_location_reached_title),
        "calendar" to stringResource(R.string.status_glance_show_calendar_title),
        "sound_mode" to stringResource(R.string.island_show_sound_mode_title),
        "network" to stringResource(R.string.island_show_network_title),
        "alarm" to stringResource(R.string.island_show_alarm_title),
        "navigation" to stringResource(R.string.island_show_navigation_title),
        "hotspot" to stringResource(R.string.island_show_hotspot_title),
        "starlink" to stringResource(R.string.island_show_starlink_title),
        "device_state" to stringResource(R.string.island_show_device_state_title),
        "devices" to stringResource(R.string.island_show_devices_title),
    )
    val modes = mapOf(
        ScreenMode.ALWAYS to stringResource(R.string.island_rule_always),
        ScreenMode.LANDSCAPE to stringResource(R.string.island_rule_landscape),
        ScreenMode.FULLSCREEN to stringResource(R.string.island_rule_fullscreen),
        ScreenMode.BOTH to stringResource(R.string.island_rule_both),
    )
    val styles = mapOf(
        Presentation.NORMAL to stringResource(R.string.island_rule_normal),
        Presentation.EXPANDED to stringResource(R.string.island_rule_expanded),
        Presentation.LINE to stringResource(R.string.island_rule_line),
        Presentation.COMPACT to stringResource(R.string.island_rule_compact),
        Presentation.HIDDEN to stringResource(R.string.island_rule_hidden),
    )
    val locations = mapOf(
        Presentation.COMPACT to stringResource(R.string.island_rule_auto_bubble),
        Presentation.COMPACT_INLINE to stringResource(R.string.island_rule_inline),
    )
    fun styleLabel(style: Presentation, group: String): String {
        if (style !in locations) return styles.getValue(style)
        val label = styles.getValue(Presentation.COMPACT)
        return if (group.isEmpty() || group == "notifications") "$label · ${locations[style]}" else label
    }
    val sourceLabel = stringResource(R.string.island_rule_source)
    val foregroundLabel = stringResource(R.string.island_rule_foreground)
    fun close() {
        editing = null
        creating = false
    }
    fun save(rule: DisplayRule?) {
        val retained = rules.filterNot { it == editing || it.target == rule?.target }
        rules = retained + listOfNotNull(rule)
        settings.putString(SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1, rules.joinToString("\n") { it.encode() })
        close()
    }

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.island_rule_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.island_rule_help), style = MaterialTheme.typography.bodySmall)
            policy.ordered.forEach { rule ->
                val t = rule.target
                val summary = listOfNotNull(
                    groups[t.group] ?: t.group,
                    if (rule.overrideHiding) stringResource(R.string.island_rule_override) else null,
                    t.source.takeIf { it.isNotEmpty() }?.let { "$sourceLabel · ${apps[it] ?: it}" },
                    t.foreground.takeIf { it.isNotEmpty() }?.let { "$foregroundLabel · ${apps[it] ?: it}" },
                )
                HorizontalDivider()
                Column(Modifier.fillMaxWidth().clickable { editing = rule }.padding(vertical = 8.dp)) {
                    Text("${modes[t.mode]} → ${styleLabel(rule.presentation, t.group)}")
                    Text(summary.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
                }
            }
            FilledTonalButton(onClick = { creating = true }) { Text(stringResource(R.string.island_rule_add)) }
            TextButton(onClick = { checking = true }) { Text(stringResource(R.string.island_rule_check)) }
        }
    }
    if (!creating && editing == null && !checking) return
    val allApps = stringResource(if (checking) R.string.island_rule_unknown else R.string.island_rule_all)
    val choices = remember(apps, allApps) { mapOf("" to allApps) + apps }
    if (checking) {
        var group by remember { mutableStateOf("notifications") }
        var source by remember { mutableStateOf("") }
        var foreground by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { checking = false },
            title = { Text(stringResource(R.string.island_rule_check)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    RuleChoice(stringResource(R.string.island_rule_group), groups - "", group) { group = it }
                    RuleChoice(sourceLabel, choices, source, true) { source = it }
                    RuleChoice(foregroundLabel, choices, foreground, true) { foreground = it }
                    HorizontalDivider()
                    for (landscape in listOf(false, true)) {
                        for (fullscreen in listOf(false, true)) {
                            val label = when {
                                landscape && fullscreen -> R.string.island_rule_both
                                landscape -> R.string.island_rule_landscape
                                fullscreen -> R.string.island_rule_full_portrait
                                else -> R.string.island_rule_portrait
                            }
                            val result = policy.resolve(group, source, foreground, landscape, fullscreen, hiding)
                            Text("${stringResource(label)} → ${styleLabel(result, group)}", Modifier.padding(vertical = 6.dp))
                        }
                    }
                    Text(stringResource(R.string.island_rule_scope), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { checking = false }) { Text(stringResource(android.R.string.ok)) } },
        )
        return
    }

    var target by remember(editing) { mutableStateOf(editing?.target ?: RuleTarget(ScreenMode.ALWAYS)) }
    var style by remember(editing) { mutableStateOf(editing?.presentation?.takeUnless { it in locations } ?: Presentation.COMPACT) }
    var location by remember(editing) {
        mutableStateOf(editing?.presentation?.takeIf { it in locations } ?: Presentation.COMPACT)
    }
    val showLocation = style == Presentation.COMPACT && (target.group.isEmpty() || target.group == "notifications")
    var overrideHiding by remember(editing) { mutableStateOf(editing?.overrideHiding ?: false) }
    var filterApps by remember(editing) {
        mutableStateOf(target.source.isNotEmpty() || target.foreground.isNotEmpty())
    }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text(stringResource(R.string.island_rule_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                RuleChoice(stringResource(R.string.island_rule_mode), modes, target.mode) { target = target.copy(mode = it) }
                RuleChoice(stringResource(R.string.island_rule_group), groups, target.group) { target = target.copy(group = it) }
                RuleChoice(stringResource(R.string.island_rule_style), styles, style) { style = it }
                if (showLocation) {
                    RuleChoice(stringResource(R.string.island_rule_icon_location), locations, location) { location = it }
                }
                if (style != Presentation.HIDDEN) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = overrideHiding, onCheckedChange = { overrideHiding = it })
                        Text(stringResource(R.string.island_rule_override))
                    }
                }
                if (filterApps) {
                    RuleChoice(sourceLabel, choices, target.source, true) { target = target.copy(source = it) }
                    RuleChoice(foregroundLabel, choices, target.foreground, true) { target = target.copy(foreground = it) }
                } else {
                    TextButton(onClick = { filterApps = true }) { Text(stringResource(R.string.island_rule_filter)) }
                }
                Text(stringResource(R.string.island_rule_hint), style = MaterialTheme.typography.bodySmall)
                if (rules.any { it != editing && it.target == target }) {
                    Text(stringResource(R.string.island_rule_replace), color = MaterialTheme.colorScheme.error)
                }
                if (editing != null) {
                    TextButton(onClick = { save(null) }) { Text(stringResource(R.string.island_rule_remove)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val presentation = if (showLocation) location else style
                save(DisplayRule(target, presentation, overrideHiding && style != Presentation.HIDDEN))
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = ::close) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun <T : Any> RuleChoice(
    title: String,
    choices: Map<T, String>,
    selected: T,
    searchable: Boolean = false,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium)
        Text(choices[selected] ?: selected.toString(), color = MaterialTheme.colorScheme.primary)
    }
    if (!open) return
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column {
                if (searchable) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.island_rule_search)) },
                    )
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(choices.entries.filter { it.value.contains(query, true) || it.key.toString().contains(query, true) }) { entry ->
                        Column(Modifier.fillMaxWidth().clickable {
                            onSelect(entry.key)
                            open = false
                        }.padding(vertical = 14.dp)) {
                            Text(entry.value, color = if (selected == entry.key) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                            if (searchable && entry.key.toString().isNotEmpty()) {
                                Text(entry.key.toString(), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

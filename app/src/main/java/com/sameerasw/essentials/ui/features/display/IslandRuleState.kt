package com.sameerasw.essentials.ui.features.display

import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.DisplayRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberRuleSettings(): SettingsRepository {
    val context = LocalContext.current
    return remember(context) { SettingsRepository(context) }
}

internal class RuleStore(private val settings: SettingsRepository) {
    private val preference = SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1
    var rules by mutableStateOf(DisplayRule.read(settings.getString(preference)))
        private set

    fun reload() {
        rules = DisplayRule.read(settings.getString(preference))
    }

    fun replace(editing: DisplayRule?, replacement: DisplayRule?) {
        persist(rules.replacing(editing, replacement))
    }

    private fun persist(updated: List<DisplayRule>) {
        rules = updated
        settings.putString(preference, updated.joinToString("\n") { it.encode() })
    }
}

internal data class RuleData(val store: RuleStore, val apps: Map<String, String>, val labels: IslandRuleLabels)

@Composable
internal fun rememberRuleData(settings: SettingsRepository): RuleData {
    val store = remember(settings) { RuleStore(settings) }
    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1) store.reload()
        }
        settings.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settings.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val appContext = LocalContext.current.applicationContext
    val pm = appContext.packageManager
    val apps by produceState<Map<String, String>>(emptyMap(), pm) {
        value = withContext(Dispatchers.IO) {
            pm.getInstalledApplications(0).map { app ->
                app.packageName to runCatching { app.loadLabel(pm).toString() }.getOrDefault(app.packageName)
            }.sortedBy { it.second.lowercase() }.toMap()
        }
    }
    val resources = LocalResources.current
    val labels = remember(resources, LocalConfiguration.current) { IslandRuleLabels(resources) }
    return remember(store, apps, labels) { RuleData(store, apps, labels) }
}

// Keep the saved tie-breaker position when editing or replacing an existing target.
internal fun List<DisplayRule>.replacing(editing: DisplayRule?, replacement: DisplayRule?): List<DisplayRule> {
    fun matches(rule: DisplayRule) = rule == editing || rule.target == replacement?.target
    val position = indexOfFirst(::matches)
    val result = filterNot(::matches).toMutableList()
    if (replacement != null) result.add(if (position < 0) result.size else position, replacement)
    return result
}

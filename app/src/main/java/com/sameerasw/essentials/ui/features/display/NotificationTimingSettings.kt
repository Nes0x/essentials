package com.sameerasw.essentials.ui.features.display

import com.sameerasw.essentials.data.repository.ForkNotificationSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.sheets.SingleAppSelectionSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandPrefToggle

@Composable
internal fun NotificationTimingSettings(settings: SettingsRepository) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    var durations by remember(settings) { mutableStateOf(settings.islandNotificationDurations()) }

    fun save(updated: Map<String, Long>) {
        durations = updated
        settings.saveIslandNotificationDurations(updated)
    }

    IslandPrefToggle(
        settingKey = SettingsRepository.KEY_ISLAND_NOTIF_TOUCH_PAUSE,
        iconRes = R.drawable.rounded_timer_24,
        title = stringResource(R.string.island_touch_pause),
        description = stringResource(R.string.island_touch_pause_desc),
        defaultValue = ForkNotificationSettings.DEFAULT_TOUCH_PAUSE,
    )
    IconToggleItem(
        iconRes = R.drawable.rounded_apps_24,
        title = stringResource(R.string.island_app_durations),
        description = stringResource(R.string.island_app_durations_desc),
        showToggle = false,
        onClick = { picking = true },
    )
    durations.forEach { (pkg, duration) ->
        key(pkg) {
            val label = remember(pkg, context) {
                val pm = context.packageManager
                runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            }
            ConfigSliderItem(
                title = label,
                value = duration / 1000f,
                onValueChange = { save(durations + (pkg to (it * 1000).toLong().coerceIn(ForkNotificationSettings.durationMs))) },
                valueRange = ForkNotificationSettings.durationSeconds,
                increment = 0.5f,
                iconRes = R.drawable.rounded_timer_24,
                valueFormatter = { "%.1f s".format(it) },
                trailingContent = {
                    IconButton(onClick = { save(durations - pkg) }) {
                        Icon(painterResource(R.drawable.rounded_delete_24), stringResource(R.string.island_reset_duration, label))
                    }
                },
            )
        }
    }
    if (picking) {
        SingleAppSelectionSheet(
            onDismissRequest = { picking = false },
            onAppSelected = { app ->
                if (app.packageName !in durations) {
                    save(durations + (app.packageName to settings.getIslandTimeoutMs().coerceIn(ForkNotificationSettings.durationMs)))
                }
            },
        )
    }
}

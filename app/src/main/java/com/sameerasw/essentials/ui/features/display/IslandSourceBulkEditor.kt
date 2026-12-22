package com.sameerasw.essentials.ui.features.display

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandSourceDefaultsPatch
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.features.display.sheets.IslandModeDropdownItem
import com.sameerasw.essentials.ui.features.display.sheets.islandLauncherOptions
import com.sameerasw.essentials.ui.features.display.sheets.islandLockOptions
import com.sameerasw.essentials.ui.features.display.sheets.islandRotationOptions

@Composable
internal fun IslandSourceBulkEditor(
    entryIds: List<String>,
    settings: SettingsRepository,
    onClose: () -> Unit,
) {
    var lock by rememberSaveable { mutableStateOf<String?>(null) }
    var launcher by rememberSaveable { mutableStateOf<String?>(null) }
    var rotation by rememberSaveable { mutableStateOf<String?>(null) }
    var brief by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var bubble by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var capsule by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val patch = IslandSourceDefaultsPatch(lock, launcher, rotation, brief, bubble, capsule)
    val capabilities = settings.islandSourceDefaultsCapabilities()
    val eligible = entryIds.count { capabilities.applicablePatch(it, patch).hasChanges }
    BackHandler(onBack = onClose)

    RulePage(R.string.island_source_bulk_title, onClose) {
        Text(stringResource(R.string.island_source_bulk_description), style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            RoundedCardContainer {
                SourceBulkOption(R.drawable.rounded_lock_24, R.string.island_lock_mode_title, lock, islandLockOptions()) { lock = it }
                SourceBulkOption(R.drawable.rounded_home_24, R.string.island_launcher_mode_title, launcher, islandLauncherOptions()) { launcher = it }
                SourceBulkOption(R.drawable.rounded_mobile_rotate_24, R.string.island_rotation_mode_title, rotation, islandRotationOptions()) { rotation = it }
                val toggleOptions = listOf(
                    true to stringResource(R.string.label_enabled),
                    false to stringResource(R.string.label_disabled),
                )
                if (entryIds.any(capabilities::supportsBriefOnly)) {
                    SourceBulkOption(R.drawable.rounded_calendar_today_24, R.string.island_brief_only_title, brief, toggleOptions) { brief = it }
                }
                if (entryIds.any { capabilities.bubbleGroup(it) != null }) {
                    SourceBulkOption(R.drawable.rounded_bubble_24, R.string.island_show_in_bubble_title, bubble, toggleOptions) { bubble = it }
                }
                if (entryIds.any { capabilities.capsuleTarget(it) != null }) {
                    SourceBulkOption(R.drawable.rounded_palette_24, R.string.island_time_chip_title, capsule, toggleOptions) { capsule = it }
                }
            }
        }
        Button(
            onClick = { confirming = true },
            enabled = eligible > 0,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.island_source_bulk_apply))
        }
    }

    if (confirming && eligible > 0) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.island_source_bulk_confirm)) },
            text = { Text(stringResource(R.string.island_source_bulk_scope, eligible, entryIds.size)) },
            confirmButton = {
                TextButton(onClick = {
                    settings.applyIslandSourceDefaults(entryIds, patch)
                    onClose()
                }) { Text(stringResource(R.string.island_source_bulk_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun <T : Any> SourceBulkOption(
    icon: Int,
    title: Int,
    value: T?,
    options: List<Pair<T, String>>,
    onSelected: (T?) -> Unit,
) {
    val choices = listOf<Pair<T?, String>>(null to stringResource(R.string.island_source_bulk_no_change)) + options
    IslandModeDropdownItem(
        iconRes = icon,
        title = stringResource(title),
        selected = value,
        options = choices,
        onSelected = onSelected,
    )
}

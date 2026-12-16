package com.sameerasw.essentials.ui.core.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.ModulePreferences
import com.sameerasw.essentials.domain.diy.DIYRepository
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleManagementSheet(viewModel: MainViewModel, onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val disabled by ModulePreferences.disabledTabs.collectAsState()
    val automations by DIYRepository.savedAutomations.collectAsState()
    val modes by ModesRepository.modes.collectAsState()
    val activeModes by ModesController.activeModeIds.collectAsState()
    val freezeApps by viewModel.freezePickedApps
    var pending by remember { mutableStateOf<DIYTabs?>(null) }

    fun change(tab: DIYTabs, enabled: Boolean) {
        HapticUtil.performVirtualKeyHaptic(view)
        if (enabled) ModulePreferences.setEnabled(context, tab, true)
        else pending = tab
    }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.modules_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.modules_intro), style = MaterialTheme.typography.bodyMedium)
            ModuleCatalog(viewModel)
            Text(stringResource(R.string.modules_runtime_section), style = MaterialTheme.typography.titleMedium)
            RoundedCardContainer {
                IconToggleItem(
                    iconRes = DIYTabs.DIY.iconRes,
                    title = stringResource(DIYTabs.DIY.displayTitle),
                    description = stringResource(R.string.modules_diy_summary, automations.count { it.isEnabled }, automations.size),
                    isChecked = DIYTabs.DIY !in disabled,
                    onCheckedChange = { change(DIYTabs.DIY, it) },
                )
            }
            Text(stringResource(R.string.modules_menu_section), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.modules_menu_desc), style = MaterialTheme.typography.bodySmall)
            RoundedCardContainer {
                listOf(DIYTabs.FREEZE, DIYTabs.MODES, DIYTabs.YOUR_ANDROID).forEach { tab ->
                    IconToggleItem(
                        iconRes = tab.iconRes,
                        title = stringResource(tab.displayTitle),
                        description = when (tab) {
                            DIYTabs.FREEZE -> stringResource(R.string.modules_freeze_summary, freezeApps.size)
                            DIYTabs.MODES -> stringResource(R.string.modules_modes_summary, activeModes.size, modes.size)
                            else -> stringResource(R.string.modules_menu_only)
                        },
                        isChecked = tab !in disabled,
                        onCheckedChange = { change(tab, it) },
                    )
                }
            }
        }
    }

    pending?.let { tab ->
        val message = when (tab) {
            DIYTabs.DIY -> stringResource(R.string.modules_diy_confirm, automations.count { it.isEnabled }, automations.size)
            DIYTabs.FREEZE -> stringResource(R.string.modules_freeze_confirm, freezeApps.size)
            DIYTabs.MODES -> stringResource(R.string.modules_modes_confirm, activeModes.size, modes.size)
            else -> stringResource(R.string.modules_menu_confirm)
        }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.modules_confirm_title, stringResource(tab.displayTitle))) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    ModulePreferences.setEnabled(context, tab, false)
                    pending = null
                }) {
                    Text(stringResource(if (tab == DIYTabs.DIY) R.string.modules_pause else R.string.modules_hide))
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

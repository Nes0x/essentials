package com.sameerasw.essentials.ui.core.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.ModulePreferences
import com.sameerasw.essentials.domain.ModuleRegistry
import com.sameerasw.essentials.domain.ModuleManager
import com.sameerasw.essentials.domain.ModuleNews
import com.sameerasw.essentials.domain.diy.DIYRepository
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleManagementSheet(
    viewModel: MainViewModel,
    onDismissRequest: () -> Unit,
    onOpenNews: () -> Unit,
) {
    val context = LocalContext.current
    val disabled by ModulePreferences.disabledTabs.collectAsState()
    val hidden by ModuleManager.unavailable.collectAsState()
    val readNews = remember(context) { ModuleNews.read(context) }
    val unread = ModuleNews.unread(readNews)
    val unreadFeatures = unread.mapNotNull { it.featureId }.toSet()
    val unreadTabs = unread.mapNotNull { it.tab }.toSet()
    val automations by DIYRepository.savedAutomations.collectAsState()
    val modes by ModesRepository.modes.collectAsState()
    val activeModes by ModesController.activeModeIds.collectAsState()
    val freezeApps by viewModel.freezePickedApps
    var disabledOnly by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<DIYTabs?>(null) }

    fun change(tab: DIYTabs, enabled: Boolean) {
        if (enabled) ModulePreferences.setEnabled(context, tab, true)
        else pending = tab
    }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.modules_title), style = MaterialTheme.typography.headlineSmall)
            ModuleDetailText(stringResource(R.string.modules_desc))
            RoundedCardContainer {
                IconToggleItem(
                    leadingIcon = { ModuleIcon(R.drawable.rounded_visibility_off_24, 40.dp, 25.dp, accent = disabledOnly) },
                    title = stringResource(R.string.modules_filter),
                    isChecked = disabledOnly,
                    onCheckedChange = { disabledOnly = it },
                )
            }
            if (disabledOnly && disabled.isEmpty() && hidden.isEmpty()) {
                ModuleDetailText(stringResource(R.string.modules_empty))
            }
            if (!disabledOnly) {
                RoundedCardContainer {
                    IconToggleItem(
                        leadingIcon = { ModuleIcon(R.drawable.rounded_auto_awesome_24) },
                        title = stringResource(R.string.modules_news_title),
                        description = if (unread.isEmpty()) {
                            stringResource(R.string.modules_news_caught_up)
                        } else {
                            stringResource(R.string.modules_news_summary, unread.size)
                        },
                        showToggle = false,
                        onClick = onOpenNews,
                        trailingContent = {
                            Icon(painterResource(R.drawable.rounded_chevron_forward_24), contentDescription = null)
                        },
                    )
                }
            }
            ModuleCatalog(unreadFeatures, disabledOnly)
            if (!disabledOnly || DIYTabs.DIY in disabled) {
                ModuleSectionTitle(stringResource(R.string.modules_runtime_section))
                RoundedCardContainer {
                    IconToggleItem(
                        leadingIcon = { ModuleIcon(DIYTabs.DIY.iconRes, accent = DIYTabs.DIY !in disabled) },
                        title = stringResource(DIYTabs.DIY.displayTitle) +
                            if (DIYTabs.DIY in unreadTabs) " · " + stringResource(R.string.modules_news_label) else "",
                        description = stringResource(
                            R.string.modules_diy_summary,
                            automations.count { it.isEnabled },
                            automations.size,
                        ),
                        isChecked = DIYTabs.DIY !in disabled,
                        onCheckedChange = { change(DIYTabs.DIY, it) },
                    )
                }
            }
            val tabs = listOf(DIYTabs.FREEZE, DIYTabs.MODES, DIYTabs.YOUR_ANDROID).filter { !disabledOnly || it in disabled }
            if (tabs.isNotEmpty()) {
                ModuleSectionTitle(stringResource(R.string.modules_menu_section))
                ModuleDetailText(stringResource(R.string.modules_menu_desc))
                RoundedCardContainer {
                    tabs.forEach { tab ->
                        IconToggleItem(
                            leadingIcon = { ModuleIcon(tab.iconRes, accent = tab !in disabled) },
                            title = stringResource(tab.displayTitle) +
                                if (tab in unreadTabs) " · " + stringResource(R.string.modules_news_label) else "",
                            description = when (tab) {
                                DIYTabs.FREEZE -> stringResource(R.string.modules_freeze_summary, freezeApps.size)
                                DIYTabs.MODES -> stringResource(R.string.modules_modes_summary, activeModes.size, modes.size)
                                else -> null
                            },
                            isChecked = tab !in disabled,
                            onCheckedChange = { change(tab, it) },
                        )
                    }
                }
            }
            if (!disabledOnly) ModuleDiagnostics()
        }
    }

    pending?.let { TabConfirmation(viewModel, it) { pending = null } }
}

@Composable
internal fun TabConfirmation(viewModel: MainViewModel, tab: DIYTabs, close: () -> Unit) {
    val context = LocalContext.current
    val automations by DIYRepository.savedAutomations.collectAsState()
    val modes by ModesRepository.modes.collectAsState()
    val activeModes by ModesController.activeModeIds.collectAsState()
    val freezeApps by viewModel.freezePickedApps
    val pauses = tab == DIYTabs.DIY
    val summary = when (tab) {
        DIYTabs.DIY -> stringResource(R.string.modules_diy_summary, automations.count { it.isEnabled }, automations.size)
        DIYTabs.FREEZE -> stringResource(R.string.modules_freeze_summary, freezeApps.size)
        DIYTabs.MODES -> stringResource(R.string.modules_modes_summary, activeModes.size, modes.size)
        else -> null
    }
    val message = stringResource(when (tab) {
        DIYTabs.DIY -> R.string.modules_diy_confirm
        DIYTabs.FREEZE -> R.string.modules_freeze_confirm
        DIYTabs.MODES -> R.string.modules_modes_confirm
        else -> R.string.modules_menu_confirm
    })
    AlertDialog(
        onDismissRequest = close,
        icon = { ModuleIcon(if (pauses) R.drawable.rounded_pause_24 else R.drawable.rounded_visibility_off_24) },
        title = { Text(stringResource(R.string.modules_confirm_title, stringResource(tab.displayTitle))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleDetailBlock(tab.iconRes, summary ?: stringResource(tab.displayTitle), accent = pauses) {
                    ModuleDetailText(message)
                }
                if (pauses) ModuleDetailText(stringResource(R.string.modules_diy_kept))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                ModulePreferences.setEnabled(context, tab, false)
                close()
            }) {
                Text(stringResource(if (pauses) R.string.modules_pause else R.string.modules_hide))
            }
        },
        dismissButton = {
            TextButton(onClick = { close() }) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

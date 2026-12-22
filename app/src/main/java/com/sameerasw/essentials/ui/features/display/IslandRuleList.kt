package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandDisplayPolicy
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RulePage(title: Int, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.rounded_arrow_back_24), stringResource(R.string.content_desc_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 680.dp).fillMaxWidth().fillMaxHeight().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun IslandRuleList(
    onBack: () -> Unit,
    onCheck: () -> Unit,
    onOpenRule: (String?) -> Unit,
    onOpenDefaults: () -> Unit,
    settings: SettingsRepository = rememberRuleSettings(),
) {
    val (store, apps, labels) = rememberRuleData(settings)
    val rules = store.rules
    val view = LocalView.current
    fun haptic() = HapticUtil.performVirtualKeyHaptic(view)
    val ordered = remember(rules) { IslandDisplayPolicy(rules).ordered }
    RulePage(R.string.island_rule_title, onBack) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                RoundedCardContainer {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_settings_motion_mode_24,
                        title = stringResource(R.string.island_rule_defaults_title),
                        description = stringResource(R.string.island_rule_defaults_summary),
                        showToggle = false,
                        onClick = { haptic(); onOpenDefaults() },
                        modifier = Modifier.whatsNewSetting("island_rule_defaults", ISLAND_BEHAVIOR_FEATURE_ID),
                    )
                }
            }
            item {
                FilledTonalButton(onClick = { haptic(); onOpenRule(null) }, modifier = Modifier.fillMaxWidth()) {
                    RuleIcon(R.drawable.rounded_add_24)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.island_rule_add))
                }
            }
            item {
                OutlinedButton(onClick = { haptic(); onCheck() }, modifier = Modifier.fillMaxWidth()) {
                    RuleIcon(R.drawable.rounded_visibility_24)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.island_rule_check))
                }
            }
            if (rules.isEmpty()) item {
                Text(stringResource(R.string.island_rule_empty), style = MaterialTheme.typography.bodyMedium)
            }
            items(ordered, key = { it.encode() }) { rule ->
                val edit = { haptic(); onOpenRule(rule.encode()) }
                val t = rule.target
                val summary = t.providerItemId?.let { stringResource(R.string.island_rule_provider_id_summary, it) }
                    ?: ruleSelectionSummary(t.groups, labels.groups, "")
                val label = labels.styleLabel(rule.presentation, t.includesNotifications)
                val toggleLabel = stringResource(R.string.island_rule_enabled)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RuleIcon(ruleStyleIcon(rule.presentation))
                        Column(Modifier.weight(1f).clickable(onClick = edit)) {
                            Text(rule.name ?: label, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            if (t.sources.isNotEmpty()) RuleSourceApps(t.sources, apps, limit = 1)
                            Text(
                                if (rule.name == null) summary else "$label · $summary",
                                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = edit) {
                            Icon(painterResource(R.drawable.rounded_edit_24), stringResource(R.string.island_rule_edit))
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { enabled ->
                                haptic()
                                store.replace(rule, rule.copy(enabled = enabled))
                            },
                            modifier = Modifier.semantics { contentDescription = "$toggleLabel: ${rule.name ?: label}" },
                        )
                    }
                }
            }
            if (rules.isNotEmpty()) item {
                RuleHelpDisclosure(
                    stringResource(R.string.island_rule_priority_title),
                    R.string.island_rule_priority_help,
                    R.string.island_rule_options_inheritance,
                )
            }
        }
    }
}

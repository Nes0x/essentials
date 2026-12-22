package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.*
import com.sameerasw.essentials.ui.core.cards.MessageIcon

@Composable
internal fun IslandRuleCheckScreen(
    onBack: () -> Unit,
    settings: SettingsRepository = rememberRuleSettings(),
) {
    val (store, apps, labels) = rememberRuleData(settings)
    val policy = remember(store.rules) { IslandDisplayPolicy(store.rules) }
    val hiding = remember(settings) { settings.islandHiding() }
    val unknown = stringResource(R.string.island_rule_unknown)
    val choices = remember(apps, unknown) { mapOf("" to unknown) + apps }
    val groups = remember(labels) { labels.groups - "" }
    var group by rememberSaveable { mutableStateOf(NOTIFICATION_RULE_GROUP) }
    var source by rememberSaveable { mutableStateOf("") }
    var foreground by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var landscape by rememberSaveable { mutableStateOf(false) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    val hasTextRules = remember(store.rules) { store.rules.any { it.enabled && it.target.notificationText != null } }
    val showText = group == NOTIFICATION_RULE_GROUP && hasTextRules
    val input = RulePreviewInput(
        PreviewSource(group, source.ifEmpty { null }, foreground.ifEmpty { null }),
        PreviewScreen(landscape, fullscreen),
        if (showText) title else "",
        if (showText) body else "",
    )
    val result = remember(policy, input, hiding) { policy.preview(input, hiding) }

    RulePage(R.string.island_rule_check, onBack) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PreviewResult(result, labels, group)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                repeat(2) { index ->
                    SegmentedButton(
                        selected = landscape == (index == 1),
                        onClick = { landscape = index == 1 },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) {
                        Text(stringResource(if (index == 1) R.string.island_rule_landscape else R.string.island_rule_portrait))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(fullscreen, role = Role.Switch) { fullscreen = it }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.island_rule_fullscreen), Modifier.weight(1f))
                Switch(fullscreen, onCheckedChange = null)
            }
            RuleChoice(stringResource(R.string.island_rule_group), groups, group, icon = R.drawable.rounded_notifications_24) { group = it }
            RuleChoice(labels.sourceLabel, choices, source, true, R.drawable.rounded_apps_24) { source = it }
            RuleChoice(labels.foregroundLabel, choices, foreground, true, R.drawable.rounded_smartphone_24) { foreground = it }
            if (showText) {
                OutlinedTextField(
                    title, { title = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.island_rule_test_title)) },
                )
                OutlinedTextField(
                    body, { body = it }, Modifier.fillMaxWidth(), maxLines = 4,
                    label = { Text(stringResource(R.string.island_rule_test_body)) },
                )
            }
        }
    }
}

@Composable
private fun PreviewResult(result: RulePreviewResult, labels: IslandRuleLabels, group: String) {
    val details = remember(result, labels) {
        listOfNotNull(
            result.grouping.takeUnless { it == NotificationGrouping.DEFAULT }?.let(labels.groupingChoices::getValue),
            labels.summary(result.options),
        ).joinToString("\n")
    }
    var expanded by remember(result) { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("rule_preview_result"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RuleIcon(ruleStyleIcon(result.style))
                Column(Modifier.weight(1f)) {
                    Text(result.name ?: stringResource(R.string.island_rule_result), style = MaterialTheme.typography.labelMedium)
                    Text(labels.styleLabel(result.style, group == NOTIFICATION_RULE_GROUP), style = MaterialTheme.typography.titleMedium)
                }
                val scope = stringResource(R.string.island_rule_scope)
                val help = if (group == PROVIDER_RULE_GROUP) scope + "\n" + stringResource(R.string.island_rule_provider_tester_help) else scope
                MessageIcon(message = help, buttonSize = 48.dp)
            }
            if (details.isNotEmpty()) {
                RuleDisclosure(stringResource(R.string.island_section_notifications), expanded, { expanded = !expanded }) {
                    Text(details, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

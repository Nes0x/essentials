package com.sameerasw.essentials.ui.features.display

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.sameerasw.essentials.utils.HapticUtil
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.*
import com.sameerasw.essentials.island.remote.ProviderDiscovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun rememberRuleSettings(): SettingsRepository {
    val context = LocalContext.current
    return remember(context) { SettingsRepository(context) }
}

private class RuleStore(private val settings: SettingsRepository) {
    private val preference = SettingsRepository.KEY_ISLAND_DISPLAY_RULES_V1
    var rules by mutableStateOf(DisplayRule.read(settings.getString(preference)))
        private set

    fun reload() {
        rules = DisplayRule.read(settings.getString(preference))
    }

    fun persist(updated: List<DisplayRule>) {
        rules = updated
        settings.putString(preference, updated.joinToString("\n") { it.encode() })
    }
}

private data class RuleData(val store: RuleStore, val apps: Map<String, String>, val labels: IslandRuleLabels)

@Composable
private fun rememberRuleData(settings: SettingsRepository): RuleData {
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

@Composable
internal fun IslandRuleList(
    settings: SettingsRepository,
    hiding: IslandHiding,
    modifier: Modifier = Modifier,
    onOpenRule: (String?) -> Unit,
) {
    val (store, apps, labels) = rememberRuleData(settings)
    val rules = store.rules
    val view = LocalView.current
    fun haptic() = HapticUtil.performVirtualKeyHaptic(view)
    val policy = remember(rules) { IslandDisplayPolicy(rules) }
    var checking by rememberSaveable { mutableStateOf(false) }
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RuleIcon(R.drawable.rounded_filter_alt_24)
                Text(stringResource(R.string.island_rule_title), style = MaterialTheme.typography.titleMedium)
            }
            if (rules.isEmpty()) {
                Text(stringResource(R.string.island_rule_empty), style = MaterialTheme.typography.bodySmall)
            }
            policy.ordered.forEach { rule ->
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
                        Column(Modifier.weight(1f).clickable { haptic(); onOpenRule(rule.encode()) }) {
                            Text(rule.name ?: label, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            if (t.sources.isNotEmpty()) RuleSourceApps(t.sources, apps, limit = 1)
                            Text(
                                if (rule.name == null) summary else "$label · $summary",
                                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { haptic(); onOpenRule(rule.encode()) }) {
                            Icon(painterResource(R.drawable.rounded_edit_24), stringResource(R.string.island_rule_edit))
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { enabled ->
                                haptic()
                                store.persist(rules.map { if (it.target == rule.target) it.copy(enabled = enabled) else it })
                            },
                            modifier = Modifier.semantics { contentDescription = "$toggleLabel: ${rule.name ?: label}" },
                        )
                    }
                }
            }
            FilledTonalButton(onClick = { haptic(); onOpenRule(null) }, modifier = Modifier.fillMaxWidth()) {
                RuleIcon(R.drawable.rounded_add_24)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.island_rule_add))
            }
            OutlinedButton(onClick = { haptic(); checking = true }, modifier = Modifier.fillMaxWidth()) {
                RuleIcon(R.drawable.rounded_visibility_24)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.island_rule_check))
            }
            if (rules.isNotEmpty()) {
                RuleHelpDisclosure(
                    stringResource(R.string.island_rule_priority_title),
                    R.string.island_rule_priority_help,
                    R.string.island_rule_options_inheritance,
                )
            }
        }
    }
    if (checking) {
        val allApps = stringResource(R.string.island_rule_unknown)
        val choices = remember(apps, allApps) { mapOf("" to allApps) + apps }
        var group by remember { mutableStateOf(NOTIFICATION_RULE_GROUP) }
        var notificationTitle by remember { mutableStateOf("") }
        var notificationBody by remember { mutableStateOf("") }
        var source by remember { mutableStateOf("") }
        var foreground by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { checking = false },
            title = { Text(stringResource(R.string.island_rule_check)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleChoice(stringResource(R.string.island_rule_group), labels.groups - "", group, icon = R.drawable.rounded_notifications_24) { group = it }
                    RuleChoice(labels.sourceLabel, choices, source, true, R.drawable.rounded_apps_24) { source = it }
                    RuleChoice(labels.foregroundLabel, choices, foreground, true, R.drawable.rounded_smartphone_24) { foreground = it }
                    val notification = if (group == NOTIFICATION_RULE_GROUP) {
                        if (rules.any { it.enabled && it.target.notificationText != null }) {
                            Text(stringResource(R.string.island_rule_test_text_help), style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(
                                value = notificationTitle,
                                onValueChange = { notificationTitle = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.island_rule_test_title)) },
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = notificationBody,
                                onValueChange = { notificationBody = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.island_rule_test_body)) },
                                maxLines = 4,
                            )
                        }
                        NotificationContent(notificationTitle, notificationBody)
                    } else null
                    if (group == PROVIDER_RULE_GROUP) {
                        Text(stringResource(R.string.island_rule_provider_tester_help), style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    for (landscape in listOf(false, true)) {
                        for (fullscreen in listOf(false, true)) {
                            val label = when {
                                landscape && fullscreen -> R.string.island_rule_both
                                landscape -> R.string.island_rule_windowed_landscape
                                fullscreen -> R.string.island_rule_full_portrait
                                else -> R.string.island_rule_windowed_portrait
                            }
                            val result = policy.resolve(group, source, foreground, landscape, fullscreen, hiding, notification)
                            val grouping = notification?.takeUnless { result == Presentation.HIDDEN }?.let {
                                policy.notificationGrouping(source, foreground, landscape, fullscreen, it)
                            }?.takeUnless { it == NotificationGrouping.DEFAULT }
                            val labelWithStyle = "${stringResource(label)} → ${labels.styleLabel(result, group == NOTIFICATION_RULE_GROUP)}"
                            val resultLabel = grouping?.let { "$labelWithStyle · ${labels.groupingChoices.getValue(it)}" } ?: labelWithStyle
                            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RuleIcon(ruleStyleIcon(result))
                                Column {
                                    Text(resultLabel)
                                    if (notification != null && result != Presentation.HIDDEN) {
                                        labels.summary(policy.notificationOptions(source, foreground, landscape, fullscreen, notification))?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                            }
                        }
                    }
                    Text(stringResource(R.string.island_rule_scope), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { checking = false }) { Text(stringResource(android.R.string.ok)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IslandRuleScreen(
    savedRule: String?,
    onClose: () -> Unit,
    isActive: Boolean = true,
    settings: SettingsRepository = rememberRuleSettings(),
) {
    val (store, apps, labels) = rememberRuleData(settings)
    val rules = store.rules
    val view = LocalView.current
    fun haptic() = HapticUtil.performVirtualKeyHaptic(view)
    val appContext = LocalContext.current.applicationContext
    val editing = remember(savedRule) { DisplayRule.read(savedRule).singleOrNull() }
    val allApps = stringResource(R.string.island_rule_all)
    val choices = remember(apps, allApps) { mapOf("" to allApps) + apps }
    fun save(rule: DisplayRule?) {
        haptic()
        // Editing in place must not change the tie-breaking order of other rules.
        val existingIndex = rules.indexOfFirst { it == editing || it.target == rule?.target }
        val retained = rules.filterNot { it == editing || it.target == rule?.target }.toMutableList()
        if (rule != null) retained.add(if (existingIndex < 0) retained.size else existingIndex.coerceAtMost(retained.size), rule)
        store.persist(retained)
        onClose()
    }

    var target by rememberSaveable(savedRule, stateSaver = RuleTargetSaver) { mutableStateOf(editing?.target ?: RuleTarget(ScreenMode.ALWAYS)) }
    var ruleName by rememberSaveable(savedRule) { mutableStateOf(editing?.name.orEmpty()) }
    val providerOnly = target.groups == setOf(PROVIDER_RULE_GROUP)
    val briefOnly = providerOnly && target.providerSurface == ProviderSurface.BRIEF
    val knownProviders by produceState<Map<String, String>>(emptyMap(), appContext, providerOnly) {
        if (providerOnly) {
            value = withContext(Dispatchers.IO) {
                ProviderDiscovery.query(appContext).associate { it.packageName to it.label }
            }
        }
    }
    val sourceApps = remember(apps, knownProviders) { apps + knownProviders }
    val providerAppChoices = remember(allApps, knownProviders, target.sources, apps) {
        mapOf("" to allApps) + knownProviders + target.sources.associateWith { sourceApps[it] ?: it }
    }
    var style by rememberSaveable(savedRule) { mutableStateOf(editing?.presentation?.takeUnless { it in labels.locations } ?: Presentation.COMPACT) }
    var location by rememberSaveable(savedRule) {
        mutableStateOf(editing?.presentation?.takeIf { it in labels.locations } ?: Presentation.COMPACT)
    }
    var textQuery by rememberSaveable(savedRule) { mutableStateOf(editing?.target?.notificationText?.query.orEmpty()) }
    var textField by rememberSaveable(savedRule) {
        mutableStateOf(editing?.target?.notificationText?.field ?: NotificationTextField.TITLE_OR_BODY)
    }
    var textMatch by rememberSaveable(savedRule) {
        mutableStateOf(editing?.target?.notificationText?.match ?: NotificationTextMatch.CONTAINS)
    }
    val textCondition = textQuery.trim().takeIf { target.includesNotifications && it.isNotEmpty() }
        ?.let { NotificationTextCondition(textField, textMatch, it) }
    val savedTarget = target.copy(
        notificationText = textCondition,
        providerItemId = target.providerItemId?.trim()?.takeIf { it.isNotEmpty() },
    )
    val effectiveStyle = if (briefOnly && style != Presentation.HIDDEN) Presentation.NORMAL else style
    val visibleStyles = remember(labels, briefOnly) {
        if (briefOnly) labels.styles.filterKeys { it == Presentation.NORMAL || it == Presentation.HIDDEN }
        else labels.styles
    }
    val showLocation = effectiveStyle == Presentation.COMPACT && target.includesNotifications
    var options by rememberSaveable(savedRule, stateSaver = RuleOptionsSaver) { mutableStateOf(editing?.options ?: NotificationOptions.Default) }
    var grouping by rememberSaveable(savedRule) { mutableStateOf(editing?.grouping ?: NotificationGrouping.DEFAULT) }
    var exceptions by rememberSaveable(savedRule, stateSaver = RuleExceptionsSaver) { mutableStateOf(editing?.exceptions.orEmpty()) }
    val presentation = if (showLocation) location else effectiveStyle
    val visible = presentation != Presentation.HIDDEN
    val configureNotifications = visible && target.includesNotifications
    val draft = DisplayRule(
        target = savedTarget,
        presentation = presentation,
        exceptions = if (visible) exceptions else emptySet(),
        enabled = editing?.enabled ?: true,
        options = if (configureNotifications) options else NotificationOptions.Default,
        grouping = if (configureNotifications) grouping else NotificationGrouping.DEFAULT,
        name = ruleName.trim().takeIf { it.isNotEmpty() },
    )
    var section by rememberSaveable(savedRule) { mutableStateOf(RuleDetails.OVERVIEW) }
    fun open(page: RuleDetails) {
        haptic()
        section = page
    }
    var reviewExpanded by rememberSaveable(savedRule) { mutableStateOf<RuleReviewDetails?>(null) }
    fun toggleReview(details: RuleReviewDetails) {
        haptic()
        reviewExpanded = if (reviewExpanded == details) null else details
    }
    fun back() {
        val parent = section.parent
        if (parent == null) onClose() else open(parent)
    }
    val title = section.title ?: if (editing == null) R.string.island_rule_add else R.string.island_rule_edit
    BackHandler(enabled = isActive && section.parent != null, onBack = ::back)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = {
                    IconButton(onClick = ::back) {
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
                key(section) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (section) {
                            RuleDetails.PRESENTATION -> {
                                visibleStyles.forEach { (option, label) ->
                                    val description = stringResource(when {
                                        providerOnly && (option == Presentation.EXPANDED || option == Presentation.LINE) -> R.string.island_rule_provider_view_help
                                        providerOnly && option == Presentation.COMPACT -> R.string.island_rule_provider_compact_help
                                        option == Presentation.NORMAL -> R.string.island_rule_normal_desc
                                        option == Presentation.EXPANDED -> R.string.island_rule_expanded_desc
                                        option == Presentation.LINE -> R.string.island_rule_line_desc
                                        option == Presentation.HIDDEN -> R.string.island_rule_hidden_desc
                                        else -> R.string.island_rule_compact_desc
                                    })
                                    Surface(
                                        color = if (effectiveStyle == option) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.medium,
                                        onClick = { haptic(); style = option },
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            RuleIcon(ruleStyleIcon(option))
                                            Column(Modifier.weight(1f)) {
                                                Text(label, style = MaterialTheme.typography.titleSmall)
                                                Text(description, style = MaterialTheme.typography.bodySmall)
                                            }
                                            RadioButton(selected = effectiveStyle == option, onClick = null)
                                        }
                                    }
                                }
                                if (showLocation) {
                                    RuleChoice(stringResource(R.string.island_rule_icon_location), labels.locations, location, icon = R.drawable.rounded_apps_24) { location = it }
                                }
                            }
                            RuleDetails.NOTIFICATIONS -> RuleNotificationSettings(
                                labels, draft, onGrouping = { grouping = it }, onOptions = { options = it },
                            )
                            RuleDetails.EXCEPTIONS -> RuleExceptions(labels, exceptions) {
                                haptic()
                                exceptions = it
                            }
                            RuleDetails.CONTENT -> {
                                RuleMultiChoice(stringResource(R.string.island_rule_group), labels.groups, "", target.groups, icon = R.drawable.rounded_notifications_24) {
                                    val keepProviderFilters = it == setOf(PROVIDER_RULE_GROUP)
                                    target = target.copy(
                                        group = it.encodeRuleValues(),
                                        providerSurface = target.providerSurface.takeIf { keepProviderFilters },
                                        providerItemId = target.providerItemId.takeIf { keepProviderFilters },
                                    )
                                }
                                RuleMultiChoice(labels.sourceLabel, if (providerOnly) providerAppChoices else choices, "", target.sources, true, R.drawable.rounded_apps_24) { sources ->
                                    target = target.copy(
                                        source = sources.encodeRuleValues(),
                                        providerItemId = target.providerItemId.takeIf { sources == target.sources },
                                    )
                                }
                                if (providerOnly) RuleProviderFilters(target, labels.providerSurfaces) { target = it }
                                if (target.includesNotifications) {
                                    OutlinedTextField(
                                        value = textQuery,
                                        onValueChange = {
                                            if (it.length <= NOTIFICATION_RULE_TEXT_LIMIT) textQuery = it
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(stringResource(R.string.island_rule_text_query)) },
                                        singleLine = true,
                                        supportingText = { Text(stringResource(R.string.island_rule_text_help)) },
                                    )
                                    if (textQuery.isNotBlank()) {
                                        RuleChoice(stringResource(R.string.island_rule_text_field), labels.textFields, textField) { textField = it }
                                        RuleChoice(stringResource(R.string.island_rule_text_match), labels.textMatches, textMatch) { textMatch = it }
                                    }
                                }
                            }
                            RuleDetails.WHEN -> {
                                RuleMultiChoice(stringResource(R.string.island_rule_mode), labels.modes, ScreenMode.ALWAYS, target.screenModes - ScreenMode.ALWAYS, icon = R.drawable.rounded_fullscreen_portrait_24) {
                                    target = target.withScreenModes(it)
                                }
                                RuleMultiChoice(labels.foregroundLabel, choices, "", target.foregroundApps, true, R.drawable.rounded_smartphone_24) {
                                    target = target.copy(foreground = it.encodeRuleValues())
                                }
                            }
                            RuleDetails.HOW -> {
                                RuleSectionRow(
                                    stringResource(R.string.island_rule_editor_presentation),
                                    labels.styleLabel(draft.presentation, draft.target.includesNotifications),
                                    ruleStyleIcon(style),
                                ) { open(RuleDetails.PRESENTATION) }
                                if (configureNotifications) {
                                    RuleSectionRow(
                                        stringResource(R.string.island_section_notifications),
                                        labels.groupingChoices.getValue(grouping),
                                        R.drawable.rounded_notifications_24,
                                    ) { open(RuleDetails.NOTIFICATIONS) }
                                }
                                if (visible) {
                                    RuleSectionRow(
                                        stringResource(R.string.island_rule_exception_short),
                                        labels.exceptions(draft.exceptions),
                                        R.drawable.rounded_visibility_24,
                                    ) { open(RuleDetails.EXCEPTIONS) }
                                }
                                RuleHelpDisclosure(
                                    stringResource(R.string.island_rule_view_help_title),
                                    if (providerOnly) R.string.island_rule_provider_action_help else R.string.island_rule_hint,
                                )
                            }
                            RuleDetails.OVERVIEW, RuleDetails.REVIEW -> {
                                val groupLabel = ruleSelectionSummary(savedTarget.groups, labels.groups, "")
                                val appSummary = savedTarget.sources.takeIf { it.isNotEmpty() }?.let {
                                    ruleSelectionSummary(it, sourceApps, "")
                                }
                                val modeLabel = ruleSelectionSummary(savedTarget.screenModes - ScreenMode.ALWAYS, labels.modes, ScreenMode.ALWAYS)
                                val foregroundSummary = savedTarget.foregroundApps.takeIf { it.isNotEmpty() }?.let {
                                    ruleSelectionSummary(it, apps, "")
                                }
                                val presentationLabel = labels.styleLabel(draft.presentation, draft.target.includesNotifications)
                                val what = listOfNotNull(
                                    appSummary, groupLabel,
                                    savedTarget.providerItemId?.let { stringResource(R.string.island_rule_provider_id_summary, it) },
                                ).joinToString(" · ")
                                val timing = listOfNotNull(modeLabel, foregroundSummary).joinToString(" · ")
                                if (section == RuleDetails.OVERVIEW) {
                                    RuleSectionRow(stringResource(R.string.island_rule_step_content), what, R.drawable.rounded_filter_alt_24) {
                                        open(RuleDetails.CONTENT)
                                    }
                                    RuleSectionRow(stringResource(R.string.island_rule_step_when), timing, R.drawable.rounded_fullscreen_portrait_24) {
                                        open(RuleDetails.WHEN)
                                    }
                                    RuleSectionRow(stringResource(R.string.island_rule_step_how), presentationLabel, ruleStyleIcon(draft.presentation)) {
                                        open(RuleDetails.HOW)
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = ruleName,
                                        onValueChange = { if (it.length <= RULE_NAME_LIMIT && it.none { char -> Character.isISOControl(char) }) ruleName = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(stringResource(R.string.island_rule_name)) },
                                        singleLine = true,
                                    )
                                    RuleDisclosure(
                                        title = stringResource(R.string.island_rule_step_content),
                                        summary = what,
                                        expanded = reviewExpanded == RuleReviewDetails.CONTENT,
                                        onToggle = { toggleReview(RuleReviewDetails.CONTENT) },
                                        modifier = Modifier.testTag("rule_review_content"),
                                    ) {
                                        RuleReviewValue(stringResource(R.string.island_rule_group), groupLabel)
                                        Text(labels.sourceLabel, style = MaterialTheme.typography.labelMedium)
                                        RuleSourceApps(savedTarget.sources, sourceApps)
                                        savedTarget.providerSurface?.let {
                                            RuleReviewValue(stringResource(R.string.island_rule_provider_surface), labels.providerSurfaces.getValue(it))
                                        }
                                        savedTarget.providerItemId?.let { RuleReviewValue(stringResource(R.string.island_rule_provider_id), it) }
                                        savedTarget.notificationText?.let {
                                            Text(stringResource(R.string.island_rule_text_summary, labels.textFields.getValue(it.field), labels.textMatches.getValue(it.match), it.query))
                                        }
                                    }
                                    RuleDisclosure(
                                        title = stringResource(R.string.island_rule_step_when),
                                        summary = timing,
                                        expanded = reviewExpanded == RuleReviewDetails.WHEN,
                                        onToggle = { toggleReview(RuleReviewDetails.WHEN) },
                                        modifier = Modifier.testTag("rule_review_when"),
                                    ) {
                                        RuleReviewValue(stringResource(R.string.island_rule_mode), modeLabel)
                                        Text(labels.foregroundLabel, style = MaterialTheme.typography.labelMedium)
                                        RuleSourceApps(savedTarget.foregroundApps, apps)
                                    }
                                    RuleDisclosure(
                                        title = stringResource(R.string.island_rule_step_how),
                                        summary = presentationLabel,
                                        expanded = reviewExpanded == RuleReviewDetails.HOW,
                                        onToggle = { toggleReview(RuleReviewDetails.HOW) },
                                        modifier = Modifier.testTag("rule_review_how"),
                                    ) {
                                        if (providerOnly && effectiveStyle != Presentation.HIDDEN && (briefOnly || effectiveStyle != Presentation.NORMAL)) {
                                            Text(stringResource(R.string.island_rule_provider_action_help), style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (effectiveStyle != Presentation.HIDDEN && target.includesNotifications) {
                                            if (grouping != NotificationGrouping.DEFAULT) {
                                                RuleReviewValue(labels.groupingLabel, labels.groupingChoices.getValue(grouping))
                                            }
                                            if (grouping == NotificationGrouping.SEPARATE) {
                                                Text(
                                                    stringResource(if (settings.isIslandNotifConversationsEnabled()) R.string.island_rule_conversation_on
                                                        else R.string.island_rule_conversation_off),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                            labels.summary(options)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                        }
                                        RuleReviewValue(stringResource(R.string.island_rule_exception_short), labels.exceptions(draft.exceptions))
                                    }
                                    if (configureNotifications) {
                                        val inherited = labels.inherited(draft)
                                        if (inherited.isNotEmpty()) {
                                            Text(stringResource(R.string.island_rule_review_inherited, inherited.joinToString(", ")),
                                                style = MaterialTheme.typography.bodySmall)
                                            InheritanceHelp()
                                        }
                                    }
                                    RuleDisclosure(
                                        title = stringResource(R.string.island_rule_priority_title),
                                        expanded = reviewExpanded == RuleReviewDetails.PRIORITY,
                                        onToggle = { toggleReview(RuleReviewDetails.PRIORITY) },
                                        modifier = Modifier.testTag("rule_review_priority"),
                                    ) {
                                        Text(stringResource(R.string.island_rule_priority_help), style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (rules.any { it != editing && it.target == savedTarget }) {
                                        Text(stringResource(R.string.island_rule_replace), color = MaterialTheme.colorScheme.error)
                                    }
                                    if (editing != null) {
                                        TextButton(onClick = { save(null) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                                            RuleIcon(R.drawable.rounded_delete_24)
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.island_rule_remove))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (section == RuleDetails.OVERVIEW) {
                        TextButton(onClick = onClose) { Text(stringResource(android.R.string.cancel)) }
                        Button(onClick = { open(RuleDetails.REVIEW) }) { Text(stringResource(R.string.island_rule_step_review)) }
                    } else {
                        TextButton(onClick = ::back) { Text(stringResource(R.string.island_rule_back)) }
                        if (section == RuleDetails.REVIEW) {
                            Button(onClick = { save(draft) }) { Text(stringResource(R.string.island_rule_save)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleNotificationSettings(
    labels: IslandRuleLabels,
    rule: DisplayRule,
    onGrouping: (NotificationGrouping) -> Unit,
    onOptions: (NotificationOptions) -> Unit,
) {
    val options = rule.options
    val grouping = rule.grouping
    InheritanceHelp()
    RuleChoice(labels.groupingLabel, labels.groupingChoices, grouping, icon = R.drawable.rounded_notifications_24) { onGrouping(it) }
    RuleChoice(labels.iconTitle, labels.icons, options.icon, icon = R.drawable.rounded_grid_view_24) {
        onOptions(options.copy(
            icon = it,
            appIconMinCount = if (it == GroupIcon.APP) options.appIconMinCount else DEFAULT_APP_ICON_MIN_COUNT,
        ))
    }
    if (options.icon == GroupIcon.APP) {
        RuleAppIconThreshold(options.appIconMinCount) { onOptions(options.copy(appIconMinCount = it)) }
    }
    RuleChoice(labels.pulseTitle, labels.pulses, options.pulse, icon = R.drawable.rounded_flash_on_24) {
        onOptions(options.copy(pulse = it))
    }
    RuleChoice(labels.panelTitle, labels.layouts, options.panel, icon = R.drawable.rounded_view_headline_24) {
        onOptions(options.copy(panel = it))
    }
    RuleChoice(labels.carouselTitle, labels.layouts, options.carousel, icon = R.drawable.rounded_swipe_right_alt_24) {
        onOptions(options.copy(carousel = it))
    }
    RuleHelpDisclosure(
        stringResource(R.string.island_rule_notification_help_title),
        R.string.island_rule_grouping_help,
        R.string.island_rule_conversation_help,
        R.string.island_rule_layout_help,
    )
}

@Composable
private fun RuleExceptions(
    labels: IslandRuleLabels,
    exceptions: Set<VisibilityException>,
    onChange: (Set<VisibilityException>) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(stringResource(R.string.island_rule_override), style = MaterialTheme.typography.bodySmall)
            VisibilityException.entries.forEach { exception ->
                val checked = exception in exceptions
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = checked,
                        role = Role.Checkbox,
                        onValueChange = { selected ->
                            onChange(if (selected) exceptions + exception else exceptions - exception)
                        },
                    ).padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RuleIcon(labels.exceptionIcons.getValue(exception))
                    Text(labels.exceptionLabels.getValue(exception), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Checkbox(checked = checked, onCheckedChange = null)
                }
            }
            TextButton(
                onClick = {
                    onChange(if (exceptions == allVisibilityExceptions) emptySet() else allVisibilityExceptions)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (exceptions == allVisibilityExceptions) R.string.island_rule_exception_clear else R.string.island_rule_exception_all))
            }
        }
    }
}

@Composable
private fun InheritanceHelp() {
    Text(stringResource(R.string.island_rule_options_inheritance), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun RuleProviderFilters(
    target: RuleTarget,
    surfaces: Map<ProviderSurface, String>,
    onChange: (RuleTarget) -> Unit,
) {
    val any = stringResource(R.string.island_rule_provider_any_surface)
    val choices = mapOf("" to any) + surfaces.mapKeys { it.key.name }
    RuleChoice(
        stringResource(R.string.island_rule_provider_surface),
        choices,
        target.providerSurface?.name.orEmpty(),
        icon = R.drawable.rounded_grid_view_24,
    ) { selection -> onChange(target.copy(providerSurface = ProviderSurface.entries.firstOrNull { it.name == selection })) }
    Text(stringResource(R.string.island_rule_provider_surface_help), style = MaterialTheme.typography.bodySmall)
    if (target.sources.size == 1) {
        OutlinedTextField(
            value = target.providerItemId.orEmpty(),
            onValueChange = {
                if (it.length <= PROVIDER_RULE_ITEM_ID_LIMIT && it.none { char -> Character.isISOControl(char) }) {
                    onChange(target.copy(providerItemId = it.takeIf { id -> id.isNotEmpty() }))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.island_rule_provider_id)) },
            singleLine = true,
            supportingText = { Text(stringResource(R.string.island_rule_provider_id_help)) },
        )
    } else {
        Text(stringResource(R.string.island_rule_provider_one_app_help), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RuleSourceApps(packages: Set<String>, apps: Map<String, String>, limit: Int = packages.size) {
    if (packages.isEmpty()) {
        Text(stringResource(R.string.island_rule_all), style = MaterialTheme.typography.bodySmall)
        return
    }
    val pm = LocalContext.current.packageManager
    val visible = packages.take(limit)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        visible.forEach { packageName ->
            key(packageName) {
                val bitmap by produceState<ImageBitmap?>(null, pm, packageName) {
                    value = withContext(Dispatchers.IO) {
                        runCatching { pm.getApplicationIcon(packageName).toBitmap(48, 48).asImageBitmap() }.getOrNull()
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val icon = bitmap
                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    else Icon(painterResource(R.drawable.rounded_apps_24), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        apps[packageName] ?: packageName, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f, fill = false), maxLines = if (limit == 1) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (packages.size > visible.size) {
            Text(stringResource(R.string.island_rule_more_apps, packages.size - visible.size), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RuleDisclosure(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = stringResource(if (expanded) R.string.island_rule_details_shown else R.string.island_rule_details_hidden)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { stateDescription = state }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    if (summary != null) Text(summary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RuleIcon(if (expanded) R.drawable.rounded_keyboard_arrow_up_24 else R.drawable.rounded_keyboard_arrow_down_24)
            }
            if (expanded) {
                HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun RuleHelpDisclosure(title: String, vararg paragraphs: Int) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    RuleDisclosure(title, expanded, onToggle = { expanded = !expanded }) {
        paragraphs.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun RuleReviewValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private enum class RuleReviewDetails { CONTENT, WHEN, HOW, PRIORITY }
private enum class RuleDetails(val title: Int? = null) {
    OVERVIEW,
    CONTENT(R.string.island_rule_step_content),
    WHEN(R.string.island_rule_step_when),
    HOW(R.string.island_rule_step_how),
    PRESENTATION(R.string.island_rule_editor_presentation),
    NOTIFICATIONS(R.string.island_section_notifications),
    EXCEPTIONS(R.string.island_rule_exception_short),
    REVIEW(R.string.island_rule_review_title);

    val parent: RuleDetails?
        get() = when (this) {
            OVERVIEW -> null
            PRESENTATION, NOTIFICATIONS, EXCEPTIONS -> HOW
            else -> OVERVIEW
        }
}

private val RuleTargetSaver = Saver<RuleTarget, String>(
    save = {
        val normalized = it.copy(notificationText = null, providerItemId = it.providerItemId?.trim()?.takeIf(String::isNotEmpty))
        DisplayRule(normalized, Presentation.NORMAL).encode()
    },
    restore = { DisplayRule.read(it).singleOrNull()?.target },
)

private val RuleOptionsSaver = Saver<NotificationOptions, String>(
    save = { it.encode().orEmpty() },
    restore = { if (it.isEmpty()) NotificationOptions.Default else NotificationOptions.read(it) },
)

private val RuleExceptionsSaver = Saver<Set<VisibilityException>, Int>(
    save = { selected -> selected.fold(0) { mask, flag -> mask or (1 shl flag.ordinal) } },
    restore = { mask -> VisibilityException.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet() },
)

@Composable
private fun RuleSectionRow(title: String, summary: String, icon: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        onClick = onClick,
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RuleIcon(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            RuleIcon(R.drawable.rounded_arrow_forward_24)
        }
    }
}

private fun ruleStyleIcon(style: Presentation): Int = when (style) {
    Presentation.NORMAL -> R.drawable.rounded_visibility_24
    Presentation.EXPANDED -> R.drawable.rounded_arrows_outward_24
    Presentation.LINE -> R.drawable.rounded_screenshot_region_24
    Presentation.COMPACT, Presentation.COMPACT_INLINE -> R.drawable.rounded_notifications_unread_24
    Presentation.HIDDEN -> R.drawable.rounded_visibility_off_24
}

@Composable
private fun RuleIcon(res: Int) {
    Icon(painterResource(res), contentDescription = null, modifier = Modifier.size(22.dp))
}

@Composable
private fun <T : Any> RuleChoice(
    title: String,
    choices: Map<T, String>,
    selected: T,
    searchable: Boolean = false,
    icon: Int = R.drawable.rounded_filter_alt_24,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val view = LocalView.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        onClick = { HapticUtil.performVirtualKeyHaptic(view); open = true },
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RuleIcon(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium)
                Text(choices[selected] ?: selected.toString(), color = MaterialTheme.colorScheme.primary)
            }
            RuleIcon(R.drawable.rounded_arrow_forward_24)
        }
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
                        Row(Modifier.fillMaxWidth().clickable {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onSelect(entry.key)
                            open = false
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selected == entry.key, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.value, color = if (selected == entry.key) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                                if (searchable && entry.key.toString().isNotEmpty() && choices.values.count { it == entry.value } > 1) {
                                    Text(entry.key.toString(), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** A small summary stays readable even when many apps are selected. */
@Composable
private fun <T : Any> ruleSelectionSummary(
    selected: Set<T>,
    choices: Map<T, String>,
    allKey: T,
): String {
    if (selected.isEmpty()) return choices.getValue(allKey)
    val labels = selected.map { choices[it] ?: it.toString() }
    val first = labels.take(3).joinToString(", ")
    return if (labels.size <= 3) first else stringResource(R.string.island_rule_more_selected, first, labels.size - 3)
}

/** The unrestricted choice is exclusive. A draft is only committed on Done. */
@Composable
private fun <T : Any> RuleMultiChoice(
    title: String,
    choices: Map<T, String>,
    allKey: T,
    selected: Set<T>,
    searchable: Boolean = false,
    icon: Int = R.drawable.rounded_filter_alt_24,
    onSelect: (Set<T>) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val view = LocalView.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        onClick = { HapticUtil.performVirtualKeyHaptic(view); open = true },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RuleIcon(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium)
                Text(ruleSelectionSummary(selected, choices, allKey), color = MaterialTheme.colorScheme.primary)
            }
            RuleIcon(R.drawable.rounded_arrow_forward_24)
        }
    }
    if (!open) return
    var draft by remember { mutableStateOf(selected) }
    var query by remember { mutableStateOf("") }
    // Preserve uninstalled apps / unknown IDs so existing rules can still be edited.
    val available = remember(choices, selected) {
        val missing = selected.filterNot { it in choices }
        if (missing.isEmpty()) choices else choices + missing.associateWith { it.toString() }
    }
    val filtered = remember(available, allKey, query) {
        available.entries.filter {
            it.key != allKey && (it.value.contains(query, true) || it.key.toString().contains(query, true))
        }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.island_rule_multi_help), style = MaterialTheme.typography.bodySmall)
                if (searchable) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.island_rule_search)) },
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        HapticUtil.performVirtualKeyHaptic(view)
                        draft = emptySet()
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = draft.isEmpty(), onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Text(choices.getValue(allKey), Modifier.weight(1f))
                }
                HorizontalDivider()
                if (draft.isNotEmpty()) {
                    Text(stringResource(R.string.island_rule_selected_count, draft.size), style = MaterialTheme.typography.labelMedium)
                }
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(filtered, key = { it.key.toString() }) { entry ->
                        val checked = entry.key in draft
                        Row(
                            Modifier.fillMaxWidth().toggleable(
                                value = checked,
                                role = Role.Checkbox,
                                onValueChange = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    draft = if (it) draft + entry.key else draft - entry.key
                                },
                            ).padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.value)
                                if (searchable) Text(entry.key.toString(), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                onSelect(draft)
                open = false
            }) { Text(stringResource(R.string.island_rule_selection_done)) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

package com.sameerasw.essentials.ui.features.modules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.ModuleManager
import com.sameerasw.essentials.domain.ModuleNews
import com.sameerasw.essentials.domain.ModuleNewsEntry
import com.sameerasw.essentials.domain.ModuleNewsGroup
import com.sameerasw.essentials.domain.ModuleNewsSource
import com.sameerasw.essentials.domain.ModulePreferences
import com.sameerasw.essentials.domain.ModuleRegistry
import com.sameerasw.essentials.domain.moduleNewsGroups
import com.sameerasw.essentials.ui.core.sheets.ModuleDetailText
import com.sameerasw.essentials.ui.core.sheets.ModuleIcon
import com.sameerasw.essentials.ui.core.sheets.ModuleSectionTitle

@Composable
internal fun ModuleNewsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var read by remember(context) { mutableStateOf(ModuleNews.read(context)) }
    val hidden by ModuleManager.unavailable.collectAsState()
    val paused by ModulePreferences.disabledTabs.collectAsState()
    ModuleNewsContent(ModuleNews.entries, read, hidden, paused, onBack) { shown ->
        read = ModuleNews.markRead(context, shown)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModuleNewsContent(
    catalog: List<ModuleNewsEntry>,
    read: Set<String>,
    hidden: Set<String>,
    paused: Set<DIYTabs>,
    onBack: () -> Unit,
    onMarkRead: (List<ModuleNewsEntry>) -> Unit,
) {
    val groups = remember(catalog, read) { moduleNewsGroups(catalog, read) }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = groups.firstOrNull { it.key == selectedKey }
    val overviewPosition = rememberLazyListState()
    val navigateBack = {
        if (selected == null) onBack() else selectedKey = null
    }
    BackHandler(enabled = selected != null, onBack = navigateBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(selected?.latest?.title ?: R.string.modules_news_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(painterResource(R.drawable.rounded_arrow_back_24), stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) { insets ->
        val listModifier = Modifier.fillMaxSize().padding(insets)
        if (selected == null) {
            val unread = ModuleNews.unread(read, catalog)
            LazyColumn(
                modifier = listModifier,
                state = overviewPosition,
                contentPadding = NewsPadding,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    NewsActions(unread, R.string.modules_news_mark_all_read, onMarkRead)
                }
                items(groups, key = { it.key }) { group ->
                    ModuleNewsSummary(group, read) { selectedKey = group.key }
                }
            }
        } else {
            key(selected.key) {
                ModuleNewsDetails(selected, read, hidden, paused, listModifier, onMarkRead)
            }
        }
    }
}

@Composable
private fun ModuleNewsSummary(group: ModuleNewsGroup, read: Set<String>, onOpen: () -> Unit) {
    val module = group.latest
    val unread = group.unread(read)
    val icon = module.tab?.iconRes ?: ModuleRegistry.features.getValue(checkNotNull(module.featureId)).iconRes
    Card(onClick = onOpen, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModuleIcon(icon, size = 40.dp, glyph = 24.dp, accent = unread.isNotEmpty())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(module.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(group.summary(read).description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unread.isNotEmpty()) {
                    Text(
                        stringResource(R.string.modules_news_summary, unread.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Icon(painterResource(R.drawable.rounded_chevron_forward_24), contentDescription = null)
        }
    }
}

@Composable
private fun ModuleNewsDetails(
    group: ModuleNewsGroup,
    read: Set<String>,
    hidden: Set<String>,
    paused: Set<DIYTabs>,
    modifier: Modifier,
    onMarkRead: (List<ModuleNewsEntry>) -> Unit,
) {
    val unread = group.unread(read)
    val changesBySource = group.changes.groupBy { it.source }
    LazyColumn(
        modifier = modifier,
        contentPadding = NewsPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            NewsActions(unread, R.string.modules_news_read, onMarkRead)
        }
        if (group.latest.isUnavailable(hidden, paused)) {
            item { ModuleDetailText(stringResource(R.string.modules_news_hidden)) }
        }
        ModuleNewsSource.entries.forEach { source ->
            val changes = changesBySource[source].orEmpty()
            if (changes.isNotEmpty()) {
                item(key = "source:${source.name}") {
                    ModuleSectionTitle(stringResource(source.heading))
                }
            }
            items(changes, key = { it.id }) { change ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (change.id !in read) {
                            Text(
                                stringResource(R.string.modules_news_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        ModuleDetailText(stringResource(change.description))
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsActions(
    unread: List<ModuleNewsEntry>,
    buttonLabel: Int,
    onMarkRead: (List<ModuleNewsEntry>) -> Unit,
) {
    if (unread.isEmpty()) return
    Column {
        ModuleDetailText(stringResource(R.string.modules_news_summary, unread.size))
        TextButton(onClick = { onMarkRead(unread) }) {
            Text(stringResource(buttonLabel))
        }
    }
}

private val NewsPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp)

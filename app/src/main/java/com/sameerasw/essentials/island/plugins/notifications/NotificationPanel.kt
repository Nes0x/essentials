package com.sameerasw.essentials.island.plugins.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.islandTextColor

@Composable
internal fun NotificationPanel(
    scope: IslandExpandedScope,
    rows: List<ActiveNotificationAlert>,
    onSelect: (String) -> Unit,
    onClear: (List<ActiveNotificationAlert>) -> Unit,
    icon: @Composable (ActiveNotificationAlert) -> Unit,
) {
    val spec = scope.spec
    val inset = spec.expandedPadding + spec.expandedCorner * 0.35f
    val canClear = rows.any { it.panelClearable }
    val maxListHeight = if (spec.maxExpandedHeight == Dp.Unspecified) 264.dp else {
        val chrome = spec.expandedOutset * 2 + spec.expandedTopPadding + spec.compactHeight +
            spec.expandedBottomPadding + (if (canClear) 48.dp else 0.dp)
        (spec.maxExpandedHeight - chrome).coerceIn(48.dp, 264.dp)
    }
    Column(
        Modifier.fillMaxWidth().padding(spec.expandedOutset)
            .padding(top = spec.expandedTopPadding, bottom = spec.expandedBottomPadding),
    ) {
        scope.CameraRow(
            start = {
                Icon(painterResource(R.drawable.rounded_notifications_unread_24), null, tint = islandTextColor())
                Text(rows.size.toString(), style = IslandTextStyles.title)
            },
            end = {
                IconButton(onClick = scope::collapse) {
                    Icon(
                        painterResource(R.drawable.rounded_keyboard_arrow_up_24),
                        stringResource(R.string.action_collapse),
                        tint = islandTextColor(),
                    )
                }
            },
        )
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = maxListHeight)) {
            items(rows, key = { it.key }) { alert ->
                val title = alert.title.ifBlank { alert.appName ?: alert.packageName }
                Row(
                    Modifier.fillMaxWidth().clickable { onSelect(alert.key) }
                        .heightIn(min = 48.dp).padding(horizontal = inset),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icon(alert)
                    Text(
                        title,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                        style = IslandTextStyles.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (alert.panelClearable) {
                        IconButton(onClick = { onClear(listOf(alert)) }) {
                            Icon(
                                painterResource(R.drawable.rounded_close_24),
                                stringResource(R.string.island_notif_hub_panel_clear, title),
                                modifier = Modifier.size(20.dp),
                                tint = islandTextColor(0.75f),
                            )
                        }
                    }
                }
            }
        }
        if (canClear) {
            TextButton(onClick = { onClear(rows) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.label_clear_all), style = IslandTextStyles.title)
            }
        }
    }
}

package com.sameerasw.essentials.island.plugins.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.ResizeHandle
import com.sameerasw.essentials.island.ui.components.rememberExpandedResize
import com.sameerasw.essentials.island.ui.components.resizableCard
import com.sameerasw.essentials.island.ui.islandTextColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

internal data class GroupNotificationRow(val key: String, val title: String, val preview: String)

@Composable
internal fun NotificationGroupList(
    scope: IslandExpandedScope,
    appLabel: String,
    rows: List<GroupNotificationRow>,
    onSelect: (String) -> Unit,
) {
    val spec = scope.spec
    val horizontalPadding = spec.expandedPadding + spec.expandedCorner * 0.35f
    val resize = scope.rememberExpandedResize(SettingsRepository.KEY_ISLAND_NOTIF_MAX_HEIGHT)
    val list = rememberLazyListState()
    val currentScope by rememberUpdatedState(scope)
    LaunchedEffect(list, scope.current) {
        if (!scope.current) return@LaunchedEffect
        snapshotFlow { list.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) {
                while (list.isScrollInProgress) {
                    currentScope.keepAlive()
                    delay(250)
                }
            }
        }
    }
    val scrollConnection = remember(list) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && (list.canScrollBackward || list.canScrollForward)) {
                    Offset(0f, available.y)
                } else Offset.Zero
        }
    }

    Column(Modifier.fillMaxWidth().resizableCard(resize).padding(spec.expandedOutset)) {
        Spacer(Modifier.height(spec.expandedTopPadding))
        scope.CameraRow(
            title = stringResource(R.string.island_rule_group_count, appLabel, rows.size),
            start = { IslandIcon(R.drawable.rounded_notifications_unread_24, size = spec.cellSize) },
        )
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f, fill = false).fillMaxWidth().nestedScroll(scrollConnection),
        ) {
            items(rows, key = { it.key }) { row ->
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = scope.current, role = Role.Button) { onSelect(row.key) }
                        .padding(horizontal = horizontalPadding, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(row.title, style = IslandTextStyles.body, color = islandTextColor(),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (row.preview.isNotBlank()) {
                        Text(row.preview, style = IslandTextStyles.body, color = islandTextColor().copy(alpha = 0.74f),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        ResizeHandle(resize, spec.expandedBottomPadding.coerceAtLeast(18.dp))
    }
}

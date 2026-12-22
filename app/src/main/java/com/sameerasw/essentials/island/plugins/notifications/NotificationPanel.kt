package com.sameerasw.essentials.island.plugins.notifications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import com.sameerasw.essentials.island.model.ShadeEntry
import com.sameerasw.essentials.island.ui.NotificationActions
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.domain.model.readableNotificationText
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.islandTextColor

internal fun togglePanelExpandedKey(currentKey: String?, requestedKey: String): String? =
    if (currentKey == requestedKey) null else requestedKey

@Composable
internal fun NotificationPanel(
    scope: IslandExpandedScope,
    slots: List<NotificationSlot>,
    onClear: (List<ActiveNotificationAlert>) -> Unit,
    entryFor: (ActiveNotificationAlert) -> ShadeEntry,
    open: (ActiveNotificationAlert) -> Unit,
    icon: @Composable (NotificationSlot) -> Unit,
) {
    val rows = remember(slots) { slots.flatMap { it.members } }
    val openGroups = remember { mutableStateMapOf<String, Boolean>() }
    val shown by remember(slots) {
        derivedStateOf {
            quickPanelRows(slots) { openGroups[it] == true }
        }
    }
    var expandedKey by remember { mutableStateOf<String?>(null) }
    val rowKeys = remember(rows) { rows.map { it.key } }
    LaunchedEffect(rowKeys) {
        if (expandedKey !in rowKeys) expandedKey = null
    }
    val spec = scope.spec
    val inset = spec.expandedPadding + spec.expandedCorner * 0.35f
    val canClear = remember(rows) { rows.any { it.panelClearable } }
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
        if (rows.isEmpty()) {
            Text(
                stringResource(R.string.panel_empty),
                style = IslandTextStyles.body,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(24.dp),
            )
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = maxListHeight)) {
            items(shown, key = { it.slot.key }) { row ->
                if (row.silentHeading) {
                    Text(
                        stringResource(R.string.panel_quick_silent_heading),
                        style = IslandTextStyles.title,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 8.dp)
                            .semantics { heading() },
                    )
                }
                val slot = row.slot
                val alert = slot.lead
                if (slot.grouped) {
                    val expanded = openGroups[slot.key] == true
                    Row(
                        Modifier.fillMaxWidth().clickable { openGroups[slot.key] = !expanded }
                            .heightIn(min = 56.dp).padding(horizontal = inset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        icon(slot)
                        Text(
                            stringResource(R.string.island_rule_group_count, alert.appName ?: alert.packageName, slot.members.size),
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            style = IslandTextStyles.title,
                        )
                        Icon(
                            painterResource(R.drawable.rounded_keyboard_arrow_down_24), null,
                            modifier = Modifier.graphicsLayer { rotationZ = if (expanded) 180f else 0f },
                        )
                    }
                    return@items
                }
                val title = alert.title.ifBlank { alert.appName ?: alert.packageName }
                val expanded by remember(alert.key) {
                    derivedStateOf(structuralEqualityPolicy()) { expandedKey == alert.key }
                }
                val preview = alert.text.ifBlank { alert.expandedText.orEmpty() }
                var drag by remember { mutableFloatStateOf(0f) }
                val clear by rememberUpdatedState { onClear(listOf(alert)) }
                val openLabel = stringResource(R.string.panel_open_notification)
                Column(
                    Modifier.fillMaxWidth()
                        .graphicsLayer { translationX = drag }
                        .pointerInput(alert.key, alert.panelClearable) {
                            if (!alert.panelClearable) return@pointerInput
                            detectHorizontalDragGestures(
                                onDragCancel = { drag = 0f },
                                onDragEnd = {
                                    val dismiss = kotlin.math.abs(drag) >= minOf(size.width * 0.28f, 80.dp.toPx())
                                    drag = 0f
                                    if (dismiss) clear()
                                },
                            ) { change, dx ->
                                change.consume()
                                drag += dx
                            }
                        },
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable {
                                expandedKey = togglePanelExpandedKey(expandedKey, alert.key)
                            }
                            .heightIn(min = 64.dp).padding(horizontal = inset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { open(alert) }, modifier = Modifier.semantics { contentDescription = openLabel }) {
                            icon(slot)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                            Text(
                                title,
                                style = IslandTextStyles.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!expanded && preview.isNotBlank()) {
                                Text(
                                    preview,
                                    modifier = Modifier.padding(top = 2.dp),
                                    style = IslandTextStyles.body.copy(color = islandTextColor(0.72f)),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!expanded) alert.image?.let { bitmap ->
                            Image(
                                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.padding(end = if (alert.panelClearable) 0.dp else 8.dp)
                                    .size(44.dp).clip(RoundedCornerShape(10.dp)),
                            )
                        }
                        if (expanded) {
                            IconButton(onClick = { expandedKey = togglePanelExpandedKey(expandedKey, alert.key) }) {
                                Icon(painterResource(R.drawable.rounded_keyboard_arrow_up_24),
                                    stringResource(R.string.action_collapse), tint = islandTextColor())
                            }
                        }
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
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(IslandMotion.size) + fadeIn(IslandMotion.contentIn()),
                        exit = shrinkVertically(IslandMotion.collapseSize) + fadeOut(IslandMotion.contentOut()),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, bottom = 12.dp)) {
                            val details = alert.readableNotificationText(alert.text, alert.isConversation)
                            if (details.isNotBlank()) {
                                Text(
                                    details,
                                    style = IslandTextStyles.body.copy(color = islandTextColor(0.86f)),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            alert.image?.let { bitmap ->
                                Image(
                                    bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                                        .padding(top = 8.dp).clip(RoundedCornerShape(12.dp)),
                                )
                            }
                            NotificationActions(entryFor(alert), scope)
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

package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.NotificationEdgeStart
import com.sameerasw.essentials.island.model.NotificationGestures
import com.sameerasw.essentials.island.model.PanelAction
import com.sameerasw.essentials.island.model.QueueOverflow
import com.sameerasw.essentials.island.service.IslandPreviewRequests
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.features.display.IslandSettingsSection
import com.sameerasw.essentials.ui.modifiers.LocalHighlightSetting
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IslandNotificationHubOptionsBottomSheet(
    viewModel: MainViewModel,
    gestures: NotificationGestures,
    onGesturesChanged: (NotificationGestures) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    val themedAppIcons = remember(settings) { settings.getBoolean(SettingsRepository.KEY_ISLAND_THEMED_APP_ICONS, false) }
    val target = LocalHighlightSetting.current
    val hub = viewModel.isIslandNotifHub.value
    val themed = viewModel.isIslandNotifThemedBubble.value && themedAppIcons

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_notif_hub_panel,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            PanelControls(gestures, onGesturesChanged)

            IslandSettingsSection(R.string.panel_shared_settings) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_check_24,
                    title = stringResource(R.string.island_notif_force_dismiss_on_open),
                    isChecked = viewModel.isIslandNotifForceDismissOnOpen.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifForceDismissOnOpen(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_force_dismiss_on_open"),
                )
            }

            if (gestures.usesQuickPanel() || target == QUICK_SILENT_SETTING) {
                IslandSettingsSection(R.string.panel_quick) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_notifications_off_24,
                        title = stringResource(R.string.panel_quick_show_silent),
                        description = stringResource(R.string.panel_quick_show_silent_desc),
                        isChecked = gestures.quickShowSilent,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onGesturesChanged(gestures.copy(quickShowSilent = it))
                        },
                        modifier = Modifier.highlight(QUICK_SILENT_SETTING),
                    )
                }
            }

            if (gestures.usesAppPanel() || target in shadeSettings) {
                IslandSettingsSection(R.string.island_notif_shade_section) {
                    var shadeTheme by remember(settings) { mutableStateOf(settings.getIslandShadeTheme()) }
                    IslandModeDropdownItem(
                        iconRes = R.drawable.rounded_palette_24,
                        title = stringResource(R.string.island_shade_theme_title),
                        selected = shadeTheme,
                        options = listOf(
                            SettingsRepository.ISLAND_SHADE_THEME_AUTO to stringResource(R.string.duo_outline_color_auto),
                            SettingsRepository.ISLAND_SHADE_THEME_LIGHT to stringResource(R.string.duo_outline_color_light),
                            SettingsRepository.ISLAND_SHADE_THEME_DARK to stringResource(R.string.duo_outline_color_dark),
                        ),
                        onSelected = {
                            shadeTheme = it
                            settings.setIslandShadeTheme(it)
                        },
                        modifier = Modifier.highlight("island_shade_theme"),
                    )
                    ConfigSliderItem(
                        title = stringResource(R.string.island_notif_dismiss_elasticity),
                        value = viewModel.islandNotifDismissElasticity.floatValue,
                        onValueChange = {
                            HapticUtil.performSliderHaptic(view)
                            viewModel.setIslandNotifDismissElasticity(it)
                        },
                        valueRange = 0f..2f,
                        increment = 0.1f,
                        iconRes = R.drawable.rounded_notifications_off_24,
                        valueFormatter = { "%.0f%%".format(it * 100) },
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_dismiss_elasticity"),
                    )
                    ConfigSliderItem(
                        title = stringResource(R.string.island_notif_preview_lines_title),
                        value = viewModel.islandNotifPreviewLines.intValue.toFloat(),
                        onValueChange = {
                            HapticUtil.performSliderHaptic(view)
                            viewModel.setIslandNotifPreviewLines(it.toInt())
                        },
                        valueRange = 1f..5f,
                        increment = 1f,
                        iconRes = R.drawable.rounded_format_size_24,
                        valueFormatter = { "${it.toInt()}" },
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_preview_lines"),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.rounded_keyboard_arrow_down_24,
                        title = stringResource(R.string.island_notif_tap_to_expand),
                        isChecked = viewModel.isIslandNotifTapToExpand.value,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandNotifTapToExpand(it)
                        },
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_tap_to_expand"),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.rounded_apps_24,
                        title = stringResource(R.string.island_notif_summaries),
                        isChecked = viewModel.isIslandNotifSummaries.value,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandNotifSummaries(it)
                        },
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_summaries"),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.ic_undo,
                        title = stringResource(R.string.island_notif_dismissal_undo),
                        isChecked = viewModel.isIslandNotifDismissalUndo.value,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandNotifDismissalUndo(it)
                        },
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_dismissal_undo"),
                    )
                }
            }

            IslandSettingsSection(R.string.island_notif_section_in_island) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_invert_colors_24,
                    title = stringResource(R.string.island_notif_themed_bubble_title),
                    infoText = if (themedAppIcons) null else stringResource(R.string.island_notif_themed_bubble_needs_themed_icons),
                    infoWarning = true,
                    isChecked = viewModel.isIslandNotifThemedBubble.value && themedAppIcons,
                    enabled = themedAppIcons,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifThemedBubble(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_themed_bubble_title"),
                )
            }

            if (hub || target?.contains("_options_island_notif_hub_") == true) {
                IslandSettingsSection(R.string.island_notif_hub_title) {
                    IslandModeDropdownItem(
                        title = stringResource(R.string.island_notif_hub_order_title),
                        selected = viewModel.islandNotifHubOrder.value,
                        options = listOf(
                            SettingsRepository.ISLAND_NOTIF_HUB_ORDER_DYNAMIC to stringResource(R.string.island_notif_hub_order_dynamic),
                            SettingsRepository.ISLAND_NOTIF_HUB_ORDER_PRIORITY to stringResource(R.string.island_notif_hub_order_priority),
                            SettingsRepository.ISLAND_NOTIF_HUB_ORDER_RECENT to stringResource(R.string.island_notif_hub_order_recent),
                        ),
                        onSelected = viewModel::setIslandNotifHubOrder,
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_order_recent_picker"),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.rounded_apps_24,
                        title = stringResource(R.string.island_notif_hub_group_apps),
                        isChecked = viewModel.isIslandNotifHubGroupByApps.value,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandNotifHubGroupByApps(it)
                        },
                        modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_group_apps"),
                    )
                    if (viewModel.isIslandNotifSkipSilent.value || target?.endsWith("_include_silent") == true) {
                        IconToggleItem(
                            iconRes = R.drawable.rounded_notifications_off_24,
                            title = stringResource(R.string.island_notif_hub_include_silent),
                            isChecked = viewModel.isIslandNotifHubIncludeSilent.value,
                            onCheckedChange = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandNotifHubIncludeSilent(it)
                            },
                            modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_include_silent"),
                        )
                    }
                    if (!themed || target?.endsWith("_chat_pictures") == true) {
                        IconToggleItem(
                            iconRes = R.drawable.rounded_person_24,
                            title = stringResource(R.string.island_notif_hub_chat_pictures),
                            isChecked = viewModel.isIslandNotifHubPreferChatPictures.value,
                            enabled = !themed,
                            onCheckedChange = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandNotifHubPreferChatPictures(it)
                            },
                            modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_chat_pictures"),
                        )
                    }
                }
                IslandSettingsSection(R.string.island_notif_hub_overflow_title) {
                    val numberLabel = stringResource(R.string.island_notif_hub_overflow_number)
                    val dotLabel = stringResource(R.string.island_notif_hub_overflow_dot)
                    val noneLabel = stringResource(R.string.island_notif_hub_overflow_none)
                    SegmentedPicker(
                        items = QueueOverflow.entries.toList(),
                        selectedItem = viewModel.islandNotifHubOverflow.value,
                        onItemSelected = { viewModel.setIslandNotifHubOverflow(it) },
                        labelProvider = {
                            when (it) {
                                QueueOverflow.Dot -> dotLabel
                                QueueOverflow.None -> noneLabel
                                else -> numberLabel
                            }
                        },
                        modifier = Modifier.fillMaxWidth().highlight("island_notification_hub_options_island_notif_hub_overflow_none_picker"),
                    )
                }
            }
        }
    }
}

private const val QUICK_SILENT_SETTING = "island_notification_hub_options_quick_show_silent"

private fun NotificationGestures.usesQuickPanel(): Boolean =
    panel == PanelAction.QUICK || resolve(hold) == PanelAction.QUICK

private val shadeSettings = setOf(
    "island_shade_theme",
    "island_notification_hub_options_island_notif_dismiss_elasticity",
    "island_notification_hub_options_island_notif_preview_lines",
    "island_notification_hub_options_island_notif_tap_to_expand",
    "island_notification_hub_options_island_notif_summaries",
    "island_notification_hub_options_island_notif_dismissal_undo",
)

// The quick panel falls back to the Essentials shade. Hold can override the preferred panel.
internal fun NotificationGestures.usesAppPanel(): Boolean =
    listOf(panel, hold).any { it == PanelAction.ESSENTIALS || it == PanelAction.QUICK }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelControls(value: NotificationGestures, update: (NotificationGestures) -> Unit) {
    val view = LocalView.current
    IslandSettingsSection(R.string.panel_opening_section) {
        PanelChoice(R.string.panel_style, value.panel, NotificationGestures.panels) { update(value.copy(panel = it)) }
        PanelChoice(R.string.panel_hold, value.hold, PanelAction.entries - PanelAction.DEFAULT) { update(value.copy(hold = it)) }
    }
    if (value.panel != PanelAction.SYSTEM) {
        IslandSettingsSection(R.string.panel_edge_title) {
            ConfigSliderItem(
                title = stringResource(R.string.panel_edge_width),
                description = stringResource(R.string.panel_edge_hint),
                value = value.edge.toFloat(),
                onValueChange = { update(value.copy(edge = it.toInt())) },
                valueRange = 0f..100f,
                increment = 10f,
                steps = 9,
                valueFormatter = { "${it.toInt()}%" },
                modifier = Modifier.highlight("island_notification_hub_options_edge"),
            )
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    R.string.panel_off to 0,
                    R.string.panel_left_half to 50,
                    R.string.panel_right_half to 50,
                    R.string.panel_full to 100,
                ).forEach { (label, percent) ->
                    val right = label == R.string.panel_right_half
                    FilterChip(
                        selected = value.edge == percent && (percent != 50 || value.right == right),
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            update(value.copy(edge = percent, right = right))
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            if (value.edge > 0) {
                IslandModeDropdownItem(
                    title = stringResource(R.string.panel_edge_start),
                    selected = value.edgeStart,
                    options = listOf(
                        NotificationEdgeStart.AUTO to stringResource(R.string.panel_edge_start_auto),
                        NotificationEdgeStart.TOP to stringResource(R.string.panel_edge_start_top),
                        NotificationEdgeStart.BELOW to stringResource(R.string.panel_edge_start_below),
                    ),
                    onSelected = { update(value.copy(edgeStart = it)) },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_24,
                    title = stringResource(R.string.panel_show_edge),
                    showToggle = false,
                    onClick = IslandPreviewRequests::showNotificationEdge,
                )
            }
        }
    }
    if (value.panel == PanelAction.SYSTEM && LocalHighlightSetting.current == "island_notification_hub_options_edge") {
        Text(stringResource(R.string.panel_android_hint), style = MaterialTheme.typography.bodyMedium)
    }
    TextButton(onClick = {
        HapticUtil.performVirtualKeyHaptic(view)
        update(NotificationGestures(quickShowSilent = value.quickShowSilent))
    }) { Text(stringResource(R.string.panel_reset)) }
}

@Composable
private fun PanelChoice(
    title: Int,
    selected: PanelAction,
    choices: List<PanelAction>,
    select: (PanelAction) -> Unit,
) {
    IslandModeDropdownItem(
        title = stringResource(title),
        selected = selected,
        options = choices.map { it to stringResource(it.labelRes()) },
        onSelected = select,
    )
}

internal fun PanelAction.labelRes() = when (this) {
    PanelAction.DEFAULT -> R.string.panel_default
    PanelAction.SELECTED -> R.string.panel_selected
    PanelAction.QUICK -> R.string.panel_quick
    PanelAction.ESSENTIALS -> R.string.panel_essentials
    PanelAction.SYSTEM -> R.string.panel_android
    PanelAction.OFF -> R.string.panel_off
}

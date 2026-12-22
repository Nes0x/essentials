/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Components
 * File: WhatsNewCustomContent.kt
 * Description: UI layout element for WhatsNewCustomContent.kt.
 */

package com.sameerasw.essentials.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.configshare.ConfigGallery
import com.sameerasw.essentials.domain.registry.WhatsNewRegistry
import com.sameerasw.essentials.island.remote.OvercastLink
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.theme.AppFontFamily
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

private data class ReleaseHighlight(
    val iconRes: Int,
    val titleRes: Int,
    val summaryRes: Int,
    val bodyRes: Int,
    val showGalleryLink: Boolean = false,
)

private val upstreamHighlights =
    listOf(
        ReleaseHighlight(
            iconRes = R.drawable.rounded_share_24,
            titleRes = R.string.whats_new_23_sharing_title,
            summaryRes = R.string.whats_new_23_sharing_summary,
            bodyRes = R.string.whats_new_23_sharing_body,
            showGalleryLink = true,
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_bubble_chart_24,
            titleRes = R.string.whats_new_23_split_title,
            summaryRes = R.string.whats_new_23_split_summary,
            bodyRes = R.string.whats_new_23_split_body,
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_search_24,
            titleRes = R.string.whats_new_23_brief_title,
            summaryRes = R.string.whats_new_23_brief_summary,
            bodyRes = R.string.whats_new_23_brief_body,
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_invert_colors_24,
            titleRes = R.string.whats_new_23_contrast_title,
            summaryRes = R.string.whats_new_23_contrast_summary,
            bodyRes = R.string.whats_new_23_contrast_body,
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_watch_24,
            titleRes = R.string.whats_new_23_wear_title,
            summaryRes = R.string.whats_new_23_wear_summary,
            bodyRes = R.string.whats_new_23_wear_body,
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_music_note_24,
            titleRes = R.string.whats_new_23_media_title,
            summaryRes = R.string.whats_new_23_media_summary,
            bodyRes = R.string.whats_new_23_media_body,
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_extension_24,
            titleRes = R.string.whats_new_23_providers_title,
            summaryRes = R.string.whats_new_23_providers_summary,
            bodyRes = R.string.whats_new_23_providers_body,
        ),
    )

private val forkHighlights = listOf(
    ReleaseHighlight(
        R.drawable.rounded_apps_24,
        R.string.whats_new_fork_modules_title,
        R.string.whats_new_fork_modules_summary,
        R.string.whats_new_fork_modules_body,
    ),
    ReleaseHighlight(
        R.drawable.rounded_notifications_unread_24,
        R.string.whats_new_fork_island_title,
        R.string.whats_new_fork_island_summary,
        R.string.whats_new_fork_island_body,
    ),
    ReleaseHighlight(
        R.drawable.rounded_settings_motion_mode_24,
        R.string.whats_new_fork_visuals_title,
        R.string.whats_new_fork_visuals_summary,
        R.string.whats_new_fork_visuals_body,
    ),
    ReleaseHighlight(
        R.drawable.rounded_wifi_calling_bar_3_24,
        R.string.whats_new_fork_motorola_title,
        R.string.whats_new_fork_motorola_summary,
        R.string.whats_new_fork_motorola_body,
    ),
    ReleaseHighlight(
        R.drawable.rounded_translate_24,
        R.string.whats_new_fork_polish_title,
        R.string.whats_new_fork_polish_summary,
        R.string.whats_new_fork_polish_body,
    ),
)

private val highlights231 = listOf(
    R.string.whats_new_fork_heading to listOf(
        ReleaseHighlight(
            R.drawable.rounded_notifications_unread_24,
            R.string.news_231_panel_title,
            R.string.news_231_panel_summary,
            R.string.island_notif_hub_panel_desc,
        ),
    ),
    R.string.whats_new_upstream_heading to listOf(
        ReleaseHighlight(
            R.drawable.rounded_apps_24,
            R.string.island_notif_shade_section,
            R.string.news_231_shade_summary,
            R.string.news_231_shade_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_bubble_chart_24,
            R.string.island_inline_peek_title,
            R.string.news_231_preview_summary,
            R.string.news_231_preview_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_format_size_24,
            R.string.feat_text_snippets_title,
            R.string.news_231_snippets_summary,
            R.string.news_231_snippets_body,
        ),
    ),
)
private val highlights232 = listOf(
    R.string.whats_new_fork_heading to listOf(
        ReleaseHighlight(
            R.drawable.rounded_settings_motion_mode_24,
            R.string.news_232_defaults_title,
            R.string.news_232_defaults_summary,
            R.string.news_232_defaults_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_filter_alt_24,
            R.string.news_232_rules_title,
            R.string.news_232_rules_summary,
            R.string.news_232_rules_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_swipe_right_alt_24,
            R.string.news_231_panel_title,
            R.string.news_232_panel_summary,
            R.string.news_232_panel_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_notifications_unread_24,
            R.string.news_232_notifications_title,
            R.string.news_232_notifications_summary,
            R.string.news_232_notifications_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_calendar_today_24,
            R.string.news_232_brief_title,
            R.string.news_232_brief_summary,
            R.string.news_232_brief_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_music_note_24,
            R.string.news_232_music_title,
            R.string.news_232_music_summary,
            R.string.news_232_music_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_apps_24,
            R.string.news_232_modules_title,
            R.string.news_232_modules_summary,
            R.string.news_232_modules_body,
        ),
    ),
    R.string.whats_new_upstream_heading to listOf(
        ReleaseHighlight(
            R.drawable.rounded_settings_motion_mode_24,
            R.string.news_232_motion_title,
            R.string.news_232_motion_summary,
            R.string.news_232_motion_body,
        ),
        ReleaseHighlight(
            R.drawable.rounded_bubble_chart_24,
            R.string.news_232_layout_title,
            R.string.news_232_layout_summary,
            R.string.news_232_layout_body,
        ),
    ),
)
private val releaseSections = if (WhatsNewRegistry.currentRelease == "23.2") {
    highlights232 + (R.string.whats_new_previous_updates to
        (highlights231.flatMap { it.second } + forkHighlights + upstreamHighlights))
} else {
    highlights231 + (R.string.whats_new_previous_updates to (forkHighlights + upstreamHighlights))
}
private val previousUpdatesStart = releaseSections.sumOf { it.second.size }

/**
 * Slot for custom content to be displayed in the "What's New" screen.
 */
@Composable
fun WhatsNewCustomContent(
    mainViewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current
    val overcastInstalled = OvercastLink.isInstalled(context)
    var expandedSection by rememberSaveable { mutableStateOf<Int?>(0) }

    LifecycleResumeEffect(Unit) {
        mainViewModel.check(context)
        onPauseOrDispose { }
    }

    fun toggle(section: Int) {
        HapticUtil.performUIHaptic(view)
        expandedSection = if (expandedSection == section) null else section
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        var offset = 0
        releaseSections.forEach { (heading, highlights) ->
            TranslatableText(
                stringResId = heading,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
            )
            highlights.forEachIndexed { itemIndex, item ->
                val index = offset + itemIndex
                WhatsNewSectionCard(
                    title = stringResource(item.titleRes),
                    summary = stringResource(item.summaryRes),
                    expanded = expandedSection == index,
                    onToggle = { toggle(index) },
                    icon = { SectionIcon(item.iconRes) },
                ) {
                    Text(
                        text = stringResource(item.bodyRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.showGalleryLink) {
                        FilledTonalButton(
                            onClick = {
                                HapticUtil.performUIHaptic(view)
                                uriHandler.openUri(ConfigGallery.WEB_URL)
                            },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_photo_library_24),
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                            TranslatableText(R.string.config_gallery_browse)
                        }
                    }
                }
            }
            offset += highlights.size
        }

        WhatsNewSectionCard(
            title = stringResource(R.string.whats_new_overcast_title),
            summary = stringResource(R.string.whats_new_overcast_summary),
            expanded = expandedSection == previousUpdatesStart,
            onToggle = { toggle(previousUpdatesStart) },
            icon = { SectionIcon(R.drawable.overcast_logo, tinted = false) },
        ) {
            Text(
                text = stringResource(R.string.whats_new_overcast_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StackedActionCard(
                iconRes = R.drawable.rounded_cloud_24,
                title = "Overcast",
                description = if (overcastInstalled) stringResource(R.string.whats_new_installed) else stringResource(R.string.whats_new_not_installed),
                actionLabel = if (overcastInstalled) stringResource(R.string.label_open_with) else stringResource(R.string.whats_new_get_play),
                actionIconRes = if (overcastInstalled) R.drawable.rounded_open_in_new_24 else R.drawable.rounded_download_24,
                isPrimaryAction = !overcastInstalled,
                onAction = {
                    if (overcastInstalled) OvercastLink.openApp(context) else OvercastLink.openInstallPage(context)
                },
            )
        }

        WhatsNewSectionCard(
            title = stringResource(R.string.whats_new_watchface_title),
            summary = stringResource(R.string.whats_new_watchface_summary),
            expanded = expandedSection == previousUpdatesStart + 1,
            onToggle = { toggle(previousUpdatesStart + 1) },
            icon = { SectionIcon(R.drawable.rounded_watch_24) },
        ) {
            TranslatableText(
                stringResId = R.string.whats_new_watchface_desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EssentialsWatchfacePromoContent()
        }
    }
}

@Composable
fun ShakeForHelpCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    mainViewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    WhatsNewSectionCard(
        title = stringResource(R.string.whats_new_shake_title),
        summary = stringResource(R.string.whats_new_shake_summary),
        expanded = expanded,
        onToggle = onToggle,
        icon = { SectionIcon(R.drawable.rounded_mobile_vibrate_24) },
    ) {
        Text(
            text = stringResource(R.string.whats_new_shake_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_vibrate_24,
                title = stringResource(R.string.label_shake_for_help),
                isChecked = mainViewModel.isShakeForHelpEnabled.value,
                onCheckedChange = { mainViewModel.setShakeForHelpEnabled(it, context) },
            )
        }

        Text(
            text = stringResource(R.string.whats_new_shake_try),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private val CARD_ICON_SIZE = 64.dp

@Composable
private fun SectionIcon(
    iconRes: Int,
    tinted: Boolean = true,
) {
    Box(
        modifier =
            Modifier
                .size(CARD_ICON_SIZE)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (tinted) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(CARD_ICON_SIZE),
            )
        }
    }
}

@Composable
private fun WhatsNewSectionCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "whatsNewChevron")

    Surface(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                icon()
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style =
                            MaterialTheme.typography.titleLarge.copy(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier.rotate(chevronRotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}

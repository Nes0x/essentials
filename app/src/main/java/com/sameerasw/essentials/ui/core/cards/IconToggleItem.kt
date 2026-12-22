/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Components
 * File: IconToggleItem.kt
 * Description: Standard settings item composable with leading icon, title, supporting text,
 * and trailing switch control.
 */

package com.sameerasw.essentials.ui.core.cards

import com.sameerasw.essentials.ui.theme.cardListItemColors
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import com.sameerasw.essentials.ui.core.controls.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import com.sameerasw.essentials.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.translation.TranslationManager
import com.sameerasw.essentials.translation.ui.TranslationBottomSheet
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.modifiers.CopyLinkMenuItem
import com.sameerasw.essentials.ui.modifiers.rememberCopyLinkAction
import com.sameerasw.essentials.utils.HapticUtil

val LocalIconToggleStatus = androidx.compose.runtime.compositionLocalOf<(@Composable () -> Unit)?> { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconToggleItem(
    iconRes: Int = 0,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    isChecked: Boolean = false,
    onCheckedChange: (Boolean) -> Unit = {},
    enabled: Boolean = true,
    onDisabledClick: (() -> Unit)? = null,
    showToggle: Boolean = true,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
    icon: Int? = null,
    checked: Boolean? = null,
    onCheckedChangeWithPosition: ((Boolean, Offset) -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    settingsIconRes: Int = R.drawable.rounded_settings_24,
    trailingContent: (@Composable () -> Unit)? = null,
    infoText: String? = null,
    onInfoClick: (() -> Unit)? = null,
    infoWarning: Boolean = false,
    infoSeverity: MessageSeverity? = null,
    dragHandle: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    statusMessage: FeatureMessage? = null,
    showSettingsWhenOff: Boolean = false,
) {
    val view = LocalView.current
    val finalIconRes = icon ?: iconRes
    val finalDescription = featureSupportingText(subtitle ?: description, infoText, statusMessage)
    val hasMessage = statusMessage != null || infoText != null || onInfoClick != null
    // A full-row touch overlay would cover the message button. Keep the row actionable
    // when it opens a permission prompt, but leave the switch itself disabled.
    val rowEnabled = enabled || (hasMessage && onDisabledClick != null)
    val finalIsChecked = checked ?: isChecked
    val finalInfoSeverity = infoSeverity ?: if (infoWarning) MessageSeverity.Warning else MessageSeverity.Information
    val isTranslationModeActive by TranslationManager.isTranslationModeEnabled

    val renderMessage: @Composable () -> Unit = {
        val status = statusMessage
        if (status != null) {
            MessageIcon(message = status.text, severity = status.severity)
        } else if (infoText != null || onInfoClick != null) {
            MessageIcon(message = infoText, severity = finalInfoSeverity, onClick = onInfoClick)
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    var translationSheetKey by remember { mutableStateOf<String?>(null) }

    // ListItem's internal clickable consumes the down/up touch events even when `enabled` is
    // false (it only skips invoking onClick), so a click modifier chained onto the same node
    // never sees an unconsumed event to react to. A sibling Box drawn on top intercepts the
    // tap before it reaches the disabled ListItem underneath.
    val disabledClickInteractionSource = remember { MutableInteractionSource() }

    val onClickAction = {
        if (enabled) {
            HapticUtil.performVirtualKeyHaptic(view)
            if (onClick != null) {
                onClick()
            } else {
                onCheckedChange(!finalIsChecked)
            }
        } else if (onDisabledClick != null) {
            HapticUtil.performVirtualKeyHaptic(view)
            onDisabledClick()
        }
    }

    val copyLinkAction = rememberCopyLinkAction(modifier)
    val onLongClickAction: (() -> Unit)? =
        if (isTranslationModeActive || copyLinkAction != null) {
            {
                HapticUtil.performVirtualKeyHaptic(view)
                showMenu = true
            }
        } else {
            null
        }

    val renderMenu: @Composable () -> Unit = {
        SegmentedDropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            if (isTranslationModeActive) {
                com.sameerasw.essentials.translation.ui.TranslationMenuItems(
                    title = title,
                    description = finalDescription ?: statusMessage?.text ?: infoText,
                    onSelectKey = { key ->
                        showMenu = false
                        translationSheetKey = key
                    },
                )
            }
            if (copyLinkAction != null) {
                CopyLinkMenuItem {
                    showMenu = false
                    copyLinkAction()
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        if (showToggle) {
            if (onClick != null) {
                ListItem(
                    onClick = {
                        if (enabled) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onClick()
                        } else if (onDisabledClick != null) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onDisabledClick()
                        }
                    },
                    onLongClick = onLongClickAction,
                    enabled = rowEnabled,
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    leadingContent =
                        if (leadingIcon != null) {
                            leadingIcon
                        } else if (finalIconRes != 0) {
                            {
                                Icon(
                                    painter = painterResource(id = finalIconRes),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                    supportingContent =
                        if (finalDescription != null) {
                            {
                                Text(
                                    text = finalDescription,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            null
                        },
                    trailingContent = {
                        AnimatedContent(
                            targetState = dragHandle != null,
                            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(140)) },
                            label = "trailingSwap",
                        ) { dragging ->
                        if (dragging) {
                            dragHandle?.invoke()
                        } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (trailingContent == null) 16.dp else 8.dp),
                        ) {
                            renderMessage()
                            trailingContent?.invoke()
                            VerticalDivider(
                                modifier =
                                    Modifier
                                        .height(32.dp)
                                        .width(1.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            Switch(
                                checked = finalIsChecked,
                                onCheckedChange = { c ->
                                    if (enabled) {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        onCheckedChange(c)
                                    }
                                },
                                enabled = enabled,
                            )
                        }
                        }
                    }
                    },
                    colors =
                        cardListItemColors(),
                    content = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        renderMenu()
                    },
                )
            } else {
                var switchCenterOffset by remember { mutableStateOf(Offset.Zero) }

                ListItem(
                    checked = finalIsChecked,
                    onCheckedChange = { c ->
                        if (dragHandle != null) {
                        } else if (enabled) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onCheckedChange(c)
                            onCheckedChangeWithPosition?.invoke(c, switchCenterOffset)
                        } else if (onDisabledClick != null) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onDisabledClick()
                        }
                    },
                    onLongClick = onLongClickAction,
                    enabled = rowEnabled,
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    leadingContent =
                        if (leadingIcon != null) {
                            leadingIcon
                        } else if (finalIconRes != 0) {
                            {
                                Icon(
                                    painter = painterResource(id = finalIconRes),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                    supportingContent =
                        if (finalDescription != null) {
                            {
                                Text(
                                    text = finalDescription,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            null
                        },
                    trailingContent = {
                        AnimatedContent(
                            targetState = dragHandle != null,
                            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(140)) },
                            label = "trailingSwap",
                        ) { dragging ->
                        if (dragging) {
                            dragHandle?.invoke()
                        } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            renderMessage()
                            if (statusMessage == null) LocalIconToggleStatus.current?.invoke()
                            if (onSettingsClick != null && enabled && (finalIsChecked || showSettingsWhenOff)) {
                                IconButton(
                                    onClick = {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        onSettingsClick()
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(id = settingsIconRes),
                                        contentDescription = stringResource(R.string.content_desc_feature_settings, title),
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                VerticalDivider(
                                    modifier =
                                        Modifier
                                            .height(28.dp)
                                            .width(1.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Switch(
                                checked = finalIsChecked,
                                onCheckedChange = null,
                                enabled = enabled,
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    val size = coords.size
                                    switchCenterOffset = Offset(
                                        x = pos.x + (size.width / 2f),
                                        y = pos.y + (size.height / 2f)
                                    )
                                },
                            )
                        }
                        }
                    }
                    },
                    colors =
                        cardListItemColors(),
                    content = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        renderMenu()
                    },
                )
            }
        } else {
            ListItem(
                onClick = onClickAction,
                onLongClick = onLongClickAction,
                enabled = rowEnabled,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                leadingContent =
                    if (leadingIcon != null) {
                            leadingIcon
                        } else if (finalIconRes != 0) {
                        {
                            Icon(
                                painter = painterResource(id = finalIconRes),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        null
                    },
                supportingContent =
                    if (finalDescription != null) {
                        {
                            Text(
                                text = finalDescription,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        null
                    },
                trailingContent = if (statusMessage != null || infoText != null || onInfoClick != null) {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            renderMessage()
                            trailingContent?.invoke()
                        }
                    }
                } else {
                    trailingContent
                },
                colors =
                    cardListItemColors(),
                content = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    renderMenu()
                },
            )
        }

        if (!enabled && onDisabledClick != null && !hasMessage) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = disabledClickInteractionSource,
                            indication = ripple(),
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                onDisabledClick()
                            },
                        ),
            )
        }
    }

    if (translationSheetKey != null) {
        TranslationBottomSheet(
            stringKey = translationSheetKey!!,
            onDismissRequest = { translationSheetKey = null },
        )
    }
}

/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Components
 * File: MessageIcon.kt
 * Description: Severity icon that reveals its full message in a dialog.
 */

package com.sameerasw.essentials.ui.core.cards

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.HapticUtil

enum class MessageSeverity {
    Information,
    Warning,
    Error,
}

@Composable
fun MessageIcon(
    message: String?,
    modifier: Modifier = Modifier,
    severity: MessageSeverity = MessageSeverity.Information,
    onClick: (() -> Unit)? = null,
    buttonSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
) {
    val view = LocalView.current
    var showDialog by remember { mutableStateOf(false) }
    val iconRes = when (severity) {
        MessageSeverity.Information -> R.drawable.rounded_help_24
        MessageSeverity.Warning -> R.drawable.rounded_warning_24
        MessageSeverity.Error -> R.drawable.rounded_dangerous_24
    }
    val contentDescriptionRes = when (severity) {
        MessageSeverity.Information -> R.string.message_show_information
        MessageSeverity.Warning -> R.string.message_show_warning
        MessageSeverity.Error -> R.string.message_show_error
    }
    val titleRes = when (severity) {
        MessageSeverity.Information -> R.string.message_information_title
        MessageSeverity.Warning -> R.string.message_warning_title
        MessageSeverity.Error -> R.string.message_error_title
    }
    val tint = when (severity) {
        MessageSeverity.Information -> MaterialTheme.colorScheme.onSurfaceVariant
        MessageSeverity.Warning -> MaterialTheme.colorScheme.tertiary
        MessageSeverity.Error -> MaterialTheme.colorScheme.error
    }

    IconButton(
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            if (onClick != null) {
                onClick()
            } else if (message != null) {
                showDialog = true
            }
        },
        modifier = modifier.size(buttonSize),
        enabled = onClick != null || message != null,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = stringResource(contentDescriptionRes),
            modifier = Modifier.size(iconSize),
            tint = tint,
        )
    }

    if (showDialog && message != null) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(titleRes)) },
            text = {
                Text(
                    text = message,
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
}

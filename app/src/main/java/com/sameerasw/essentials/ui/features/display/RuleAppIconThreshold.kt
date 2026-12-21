package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.parseAppIconMinCount

@Composable
internal fun RuleAppIconThreshold(minCount: Int, onChange: (Int) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val summary = LocalContext.current.resources.getQuantityString(R.plurals.island_rule_app_icon_from, minCount, minCount)
    OutlinedButton(onClick = {
        input = minCount.toString()
        editing = true
    }) {
        Text(summary)
    }

    if (!editing) return
    val valid = parseAppIconMinCount(input)
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text(stringResource(R.string.island_rule_app_icon_threshold)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.island_rule_app_icon_count_help), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = input,
                    onValueChange = { value -> if (value.length <= 10 && value.all { it in '0'..'9' }) input = value },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.island_rule_app_icon_count)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = valid == null,
                    supportingText = if (valid == null) {
                        { Text(stringResource(R.string.island_rule_app_icon_count_error)) }
                    } else null,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid != null,
                onClick = {
                    valid?.let(onChange)
                    editing = false
                },
            ) { Text(stringResource(R.string.island_rule_selection_done)) }
        },
        dismissButton = {
            TextButton(onClick = { editing = false }) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

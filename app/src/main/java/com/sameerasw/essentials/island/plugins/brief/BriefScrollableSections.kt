package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Keep every enabled section reachable on compact screens rather than dropping the tail. */
@Composable
internal fun BriefScrollableSections(
    maxHeight: Dp,
    onInteraction: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    val interact by rememberUpdatedState(onInteraction)
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) {
                while (scroll.isScrollInProgress) {
                    interact()
                    delay(200)
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(scroll, enabled = scroll.maxValue > 0)) { content() }
}

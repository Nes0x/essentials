package com.sameerasw.essentials.island.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** Anchor the panel to the top of the screen, like the Island's expanded surface. */
@Composable
internal fun QuickPanelMotion(
    open: Boolean,
    onExited: () -> Unit,
    scrim: @Composable (Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = open
    val transition = rememberTransition(state, label = "Quick panel")
    val fade by transition.animateFloat(
        transitionSpec = { if (targetState) IslandMotion.contentIn() else IslandMotion.contentOut() },
        label = "Quick panel scrim",
    ) { if (it) 1f else 0f }
    val exited by rememberUpdatedState(onExited)
    val finished = !open && state.isIdle && !state.currentState
    LaunchedEffect(finished) {
        if (finished) exited()
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        scrim(fade)
        transition.AnimatedVisibility(
            visible = { it },
            enter = expandIn(
                IslandMotion.size,
                expandFrom = Alignment.TopCenter,
                initialSize = ::compactPanelSize,
            ) + fadeIn(IslandMotion.contentIn()),
            exit = shrinkOut(
                IslandMotion.collapseSize,
                shrinkTowards = Alignment.TopCenter,
                targetSize = ::compactPanelSize,
            ) + fadeOut(IslandMotion.contentOut()),
        ) {
            content()
        }
    }
}

private fun compactPanelSize(full: IntSize) =
    IntSize((full.width * 0.42f).roundToInt(), (full.height * 0.13f).roundToInt())

package com.sameerasw.essentials.ui.features.display

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.plugins.media.MediaSurface

/** Local sample only. No overlay, no notification, no continuous animation. */
@Composable
internal fun ProgressiveFeatherPreview(
    strength: Float,
    reachDp: Float,
    transparencyIntensity: Float,
) {
    val pulse = remember { Animatable(1f) }
    var replay by remember { mutableIntStateOf(0) }
    val lastReplay = remember { intArrayOf(0) }
    // Slider changes return the preview to peak intensity. Replaying a pulse
    // uses the same renderer, then restores the static sample for comparison.
    LaunchedEffect(replay, strength, reachDp, transparencyIntensity) {
        val shouldReplay = replay != lastReplay[0]
        lastReplay[0] = replay
        if (shouldReplay) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(250, easing = LinearEasing))
            pulse.animateTo(0f, tween(1200, easing = LinearEasing))
        }
        pulse.snapTo(1f)
    }
    Column(Modifier.fillMaxWidth().padding(12.dp)) {
        Text(stringResource(R.string.island_progressive_blur_preview), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.island_progressive_blur_preview_desc), style = MaterialTheme.typography.bodySmall)
        Box(
            Modifier.fillMaxWidth().height(116.dp)
                .background(
                    Brush.horizontalGradient(listOf(Color(0xFF689AB6), Color(0xFFD8B47A), Color(0xFF9B80BA))),
                    MaterialTheme.shapes.medium,
                )
                .padding(12.dp),
        ) {
            MediaSurface(
                accent = MaterialTheme.colorScheme.primary,
                corner = 24.dp,
                pulse = { pulse.value },
                geometry = null,
                camera = { null },
                modifier = Modifier.matchParentSize(),
                transparent = true,
                transparencyIntensity = transparencyIntensity,
                progressiveBlur = true,
                glowIntensity = 0f,
                exactProgressiveBlur = false,
                featherStrength = strength,
                featherReachDp = reachDp,
            )
        }
        TextButton(onClick = { replay++ }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.island_progressive_blur_replay))
        }
    }
}

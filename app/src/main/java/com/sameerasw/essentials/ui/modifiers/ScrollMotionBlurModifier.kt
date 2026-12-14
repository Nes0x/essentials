/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: ScrollMotionBlurModifier.kt
 * Description: AGSL directional motion blur modifier for scrollable content.
 */

package com.sameerasw.essentials.ui.modifiers

import android.content.Context
import android.content.SharedPreferences
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.collectLatest
import com.sameerasw.essentials.ui.theme.LocalReducedVisualCost
import org.intellij.lang.annotations.Language
import kotlin.math.abs

@Language("AGSL")
private const val DIRECTIONAL_BLUR_AGSL = """
    uniform shader composable;
    uniform float2 resolution;
    uniform float scrollVelocity;
    uniform float isHorizontal;
    uniform float blurScale;

    half4 main(float2 fragCoord) {
        const int SAMPLES = 10;
        half4 color = half4(0.0);
        float totalWeight = 0.0;
        
        // Scale velocity to pixel blur magnitude with max clamping
        float blurMagnitude = clamp(scrollVelocity * 22.0 * blurScale, -60.0, 60.0);

        for (int i = 0; i < SAMPLES; i++) {
            float offset = (float(i) / float(SAMPLES - 1) - 0.5) * blurMagnitude;
            
            float2 sampleCoord;
            if (isHorizontal > 0.5) {
                float clampedX = clamp(fragCoord.x + offset, 0.0, resolution.x);
                sampleCoord = float2(clampedX, fragCoord.y);
            } else {
                float clampedY = clamp(fragCoord.y + offset, 0.0, resolution.y);
                sampleCoord = float2(fragCoord.x, clampedY);
            }
            
            // Linear decay weight for trailing effect
            float weight = 1.0 - abs(offset / (abs(blurMagnitude) + 0.001)) * 0.5;
            
            color += composable.eval(sampleCoord) * weight;
            totalWeight += weight;
        }

        return color / totalWeight;
    }
"""

/** Observe the scroll state instead of scheduling a frame callback forever.
 * The single collector owns both active sampling and the settling animation.
 */
@Composable
private fun rememberScrollBlurVelocity(
    key: Any,
    isScrolling: () -> Boolean,
    position: () -> ScrollBlurPosition,
): Animatable<Float, *> {
    val velocity = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        snapshotFlow { isScrolling() }.collectLatest { active ->
            if (!active) {
                if (velocity.value != 0f) velocity.animateTo(0f, tween(60))
                return@collectLatest
            }
            var previous = position()
            var previousTime = 0L
            while (isActive) {
                val next = withFrameNanos { now ->
                    val current = position()
                    val value = if (previousTime == 0L) 0f else ScrollBlurMath.velocity(
                        previousVelocity = velocity.value,
                        delta = current.deltaFrom(previous),
                        dtMs = (now - previousTime) / 1_000_000f,
                        scrolling = isScrolling(),
                    )
                    previous = current
                    previousTime = now
                    value
                }
                velocity.snapTo(next)
            }
        }
    }
    return velocity
}

fun Modifier.scrollMotionBlur(
    scrollState: ScrollState,
    enabled: Boolean = true,
    isHorizontal: Boolean = false,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed Modifier
    val velocity = rememberScrollBlurVelocity(scrollState, { scrollState.isScrollInProgress }) {
        ScrollBlurPosition(0, scrollState.value.toFloat(), 0f)
    }
    Api33ScrollBlur.applyScrollMotionBlur(Modifier, velocity, isHorizontal)
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33ScrollBlur {
    @Composable
    fun applyScrollMotionBlur(
        modifier: Modifier,
        animatedVelocity: Animatable<Float, *>,
        isHorizontal: Boolean,
    ): Modifier {
        val context = LocalContext.current
        val prefs = remember(context) { context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE) }
        var blurScale by remember { mutableFloatStateOf(prefs.getFloat("motion_blur_scale", 1.0f)) }

        DisposableEffect(prefs) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == "motion_blur_scale") {
                    blurScale = prefs.getFloat("motion_blur_scale", 1.0f)
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose {
                prefs.unregisterOnSharedPreferenceChangeListener(listener)
            }
        }

        val reduced = LocalReducedVisualCost.current
        val shader = remember(reduced) {
            RuntimeShader(if (reduced) DIRECTIONAL_BLUR_AGSL.replace("SAMPLES = 10", "SAMPLES = 5") else DIRECTIONAL_BLUR_AGSL)
        }

        return modifier.graphicsLayer {
            val vel = animatedVelocity.value
            if (abs(vel) > 0.05f) {
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("scrollVelocity", vel)
                shader.setFloatUniform("isHorizontal", if (isHorizontal) 1.0f else 0.0f)
                shader.setFloatUniform("blurScale", blurScale)

                renderEffect = RenderEffect
                    .createRuntimeShaderEffect(shader, "composable")
                    .asComposeRenderEffect()
            } else {
                renderEffect = null
            }
        }
    }
}

fun Modifier.scrollMotionBlur(
    lazyListState: LazyListState,
    enabled: Boolean = true,
    isHorizontal: Boolean = false,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed Modifier
    val velocity = rememberScrollBlurVelocity(lazyListState, { lazyListState.isScrollInProgress }) {
        ScrollBlurPosition(lazyListState.firstVisibleItemIndex, lazyListState.firstVisibleItemScrollOffset.toFloat(), 80f)
    }
    Api33ScrollBlur.applyScrollMotionBlur(Modifier, velocity, isHorizontal)
}

fun Modifier.scrollMotionBlur(
    gridState: LazyGridState,
    enabled: Boolean = true,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed Modifier
    val velocity = rememberScrollBlurVelocity(gridState, { gridState.isScrollInProgress }) {
        ScrollBlurPosition(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset.toFloat(), 80f)
    }
    Api33ScrollBlur.applyScrollMotionBlur(Modifier, velocity, false)
}

fun Modifier.scrollMotionBlur(
    pagerState: PagerState,
    enabled: Boolean = true,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed Modifier
    val velocity = rememberScrollBlurVelocity(pagerState, { pagerState.isScrollInProgress }) {
        ScrollBlurPosition(pagerState.currentPage, pagerState.currentPageOffsetFraction * 400f, 400f)
    }
    Api33ScrollBlur.applyScrollMotionBlur(Modifier, velocity, true)
}

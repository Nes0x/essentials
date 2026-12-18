package com.sameerasw.essentials.island.plugins.media

import android.graphics.BlurMaskFilter
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.plugins.media.particles.MediaCameraClearance
import com.sameerasw.essentials.island.plugins.media.particles.MediaCameraGeometry
import com.sameerasw.essentials.island.plugins.media.particles.MediaVisualGeometry
import kotlin.math.max
import kotlin.math.min
import com.sameerasw.essentials.island.ui.MovingGlowLink
import com.sameerasw.essentials.island.ui.drawMovingGlow
import com.sameerasw.essentials.island.ui.movingGlowFrame
import com.sameerasw.essentials.island.ui.rememberMovingGlowClock
import com.sameerasw.essentials.island.ui.rememberPowerSaveMode

private class SurfaceGradient(val center: Offset, val radiusX: Float, val radiusY: Float, val stops: FloatArray)

private fun surfaceGradient(rect: Rect, camera: MediaCameraGeometry?, clearance: Float): SurfaceGradient {
    val blackRadius = (camera?.radius?.coerceAtLeast(0f) ?: 0f) + clearance
    val radiusX = max(rect.width * 1.525f, blackRadius * 1.05f).coerceAtLeast(1f)
    val radiusY = max(rect.height * 1.525f, blackRadius * 1.05f).coerceAtLeast(1f)
    val first = max(0.05f, blackRadius / min(radiusX, radiusY)).coerceAtMost(0.96f)
    val stops = floatArrayOf(0.05f, 0.25f, 0.45f, 0.65f, 0.85f, 1f)
        .map { first + (it - 0.05f) / 0.95f * (1f - first) }.toFloatArray()
    return SurfaceGradient(camera?.center ?: Offset(rect.center.x, rect.top + rect.height * 0.175f), radiusX, radiusY, stops)
}

private class GlowLayer {
    val path = android.graphics.Path().apply { fillType = android.graphics.Path.FillType.EVEN_ODD }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var maskRadius = -1f
}

private fun cornerRadii(top: Float, bottom: Float) = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)

private fun DrawScope.innerGlow(layer: GlowLayer, rect: Rect, corner: Float, bottomCorner: Float, color: Color, radius: Float, spread: Float, dy: Float) {
    val innerCorner = (corner - spread).coerceAtLeast(0f)
    val innerBottom = (bottomCorner - spread).coerceAtLeast(0f)
    val reach = radius * 2f + abs(dy) + spread
    layer.path.rewind()
    layer.path.addRect(rect.left - reach, rect.top - reach, rect.right + reach, rect.bottom + reach, android.graphics.Path.Direction.CW)
    layer.path.addRoundRect(rect.left + spread, rect.top + spread + dy, rect.right - spread, rect.bottom - spread + dy, cornerRadii(innerCorner, innerBottom), android.graphics.Path.Direction.CW)
    if (layer.maskRadius != radius) {
        layer.maskRadius = radius
        layer.paint.maskFilter = if (radius > 0f) BlurMaskFilter(radius / 2f, BlurMaskFilter.Blur.NORMAL) else null
    }
    layer.paint.color = color.toArgb()
    drawContext.canvas.nativeCanvas.drawPath(layer.path, layer.paint)
}

private val MovingGlowBand = 110.dp

private fun shadowClearUntil(rect: Rect, corner: Float, camera: MediaCameraGeometry?, clearance: Float): Float =
    max(rect.top + corner, camera?.takeIf { it.radius > 0f }?.let { it.center.y + it.radius + clearance } ?: rect.top)

@Composable
fun MediaSurface(
    accent: Color,
    corner: Dp,
    pulse: () -> Float,
    geometry: (() -> MediaVisualGeometry)?,
    camera: () -> MediaCameraGeometry?,
    modifier: Modifier = Modifier,
    transparent: Boolean = true,
    transparencyIntensity: Float = 1f,
    progressiveBlur: Boolean = true,
    glowIntensity: Float = 1f,
    glowSize: Float = 1f,
    glowRim: Boolean = true,
    exactProgressiveBlur: Boolean = false,
    reducedVisualCost: Boolean = false,
    surfaceVisible: () -> Boolean = { true },
    featherStrength: Float = ProgressiveFeather.DEFAULT_STRENGTH,
    featherReachDp: Float = ProgressiveFeather.DEFAULT_REACH_DP,
) {
    val accentState = rememberUpdatedState(accent)
    var viewportHeight by remember { mutableIntStateOf(1) }
    val glowSource = MovingGlowLink.player
    val powerSave = rememberPowerSaveMode()
    val currentVisibility = rememberUpdatedState(surfaceVisible)
    val surfaceShown by remember { derivedStateOf { currentVisibility.value() } }
    val moving = glowSource != null && !powerSave && glowIntensity > 0f && surfaceShown
    val glowSourceState = rememberUpdatedState(glowSource.takeIf { moving })
    val glowClock = rememberMovingGlowClock(moving, if (reducedVisualCost) 30 else 0)
    val hsv = remember { FloatArray(3) }
    val softGlow = remember { GlowLayer() }
    val rimGlow = remember { GlowLayer() }
    val cardPath = remember { Path() }
    val currentPulse = rememberUpdatedState(pulse)
    val hasBlurPulse by remember { derivedStateOf { currentPulse.value() > 0f } }
    // A zero-radius pulse does not need a full viewport blur layer.
    val blurModifier = if (!transparent || !progressiveBlur || !exactProgressiveBlur || !hasBlurPulse) Modifier else Modifier.blur {
        edgeTreatment = if (geometry != null) BlurredEdgeTreatment.Unbounded else BlurredEdgeTreatment.Rectangle
        val p = pulse().coerceIn(0f, 1f)
        val rect = geometry?.invoke()?.bounds
        val top = ((rect?.top ?: 0f) / viewportHeight).coerceIn(0f, 1f)
        val bottom = ((rect?.bottom ?: viewportHeight.toFloat()) / viewportHeight).coerceIn(top, 1f)
        blurRadiusSpec = BlurRadiusSpec.verticalGradient(
            listOf(0f to 2f, top to 2f, bottom to 16f, 1f to 16f)
                .distinctBy { it.first }
                .map { (position, value) -> BlurStop(position, value.dp * p) },
        )
    }
    fun surfaceRect(size: Size): Pair<Rect, Float> {
        val g = geometry?.invoke()
        val rect = g?.bounds ?: Rect(0f, 0f, size.width, size.height)
        return rect to (g?.cornerRadius ?: 0f)
    }
    fun bottomCorner(top: Float): Float {
        val g = geometry?.invoke() ?: return top
        return g.bottomCornerRadius.coerceIn(0f, minOf(g.bounds.width, g.bounds.height).coerceAtLeast(0f) / 2f)
    }
    Box(modifier.onSizeChanged { viewportHeight = it.height.coerceAtLeast(1) }) {
        Box(Modifier.matchParentSize().then(blurModifier)) {
            Box(Modifier.matchParentSize().drawWithCache {
                val (rect, geometryCorner) = surfaceRect(size)
                val cornerPx = (if (geometry != null) geometryCorner else corner.toPx())
                    .coerceIn(0f, minOf(rect.width, rect.height).coerceAtLeast(0f) / 2f)
                val bottomPx = bottomCorner(cornerPx)
                val fillPath = android.graphics.Path().apply {
                    addRoundRect(rect.left, rect.top, rect.right, rect.bottom, cornerRadii(cornerPx, bottomPx), android.graphics.Path.Direction.CW)
                }
                val gradient = surfaceGradient(rect, camera(), MediaCameraClearance.toPx())
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        0f, 0f, 1f,
                        if (transparent) {
                            intArrayOf(0xFF, 0xF2, 0xE6, 0xCC, 0x8C, 0x80).mapIndexed { index, base ->
                                val alpha = if (index == 0) base else (255 - (255 - base) * transparencyIntensity).toInt().coerceIn(0, 255)
                                alpha shl 24
                            }.toIntArray()
                        } else {
                            IntArray(6) { 0xFF000000.toInt() }
                        },
                        gradient.stops,
                        Shader.TileMode.CLAMP,
                    ).apply {
                        setLocalMatrix(Matrix().apply {
                            setScale(gradient.radiusX, gradient.radiusY)
                            postTranslate(gradient.center.x, gradient.center.y)
                        })
                    }
                }
                // Fade the silhouette itself, not just a faint outline beyond it.
                // Disjoint rings preserve the radial fill's original transparency
                // without stacking alpha or filtering a viewport-sized texture.
                val featherEnabled = transparent && progressiveBlur && !exactProgressiveBlur
                val strength = ProgressiveFeather.strength(featherStrength)
                val featherMaxPx = ProgressiveFeather.reachDp(featherReachDp).dp.toPx()
                val ringPath = android.graphics.Path()
                val radii = FloatArray(8)
                fun addInsetShape(path: android.graphics.Path, depth: Float) {
                    val side = depth * ProgressiveFeather.SIDE_INSET_RATIO
                    val top = depth * ProgressiveFeather.TOP_INSET_RATIO
                    val left = rect.left + side
                    val right = rect.right - side
                    val upper = rect.top + top
                    val lower = rect.bottom - depth
                    val limit = minOf(right - left, lower - upper).coerceAtLeast(0f) / 2f
                    val topRadius = (cornerPx - top).coerceIn(0f, limit)
                    val lowerRadius = (bottomPx - depth * 0.55f).coerceIn(0f, limit)
                    for (i in 0..3) radii[i] = topRadius
                    for (i in 4..7) radii[i] = lowerRadius
                    path.addRoundRect(left, upper, right, lower, radii, android.graphics.Path.Direction.CW)
                }
                onDrawBehind {
                    if (rect.width <= 0f || rect.height <= 0f) return@onDrawBehind
                    val canvas = drawContext.canvas.nativeCanvas
                    val activation = if (featherEnabled && strength > 0f) currentPulse.value() else 0f
                    val depth = ProgressiveFeather.depth(featherMaxPx, activation, rect.width, rect.height)
                    if (depth < 0.5f) {
                        paint.alpha = 255
                        canvas.drawPath(fillPath, paint)
                    } else {
                        val count = ProgressiveFeather.ringAlphas.size
                        for (i in 0 until count) {
                            ringPath.rewind()
                            ringPath.fillType = android.graphics.Path.FillType.EVEN_ODD
                            addInsetShape(ringPath, depth * i / count)
                            addInsetShape(ringPath, depth * (i + 1) / count)
                            paint.alpha = ProgressiveFeather.ringAlpha(ProgressiveFeather.ringAlphas[i], strength, activation)
                            canvas.drawPath(ringPath, paint)
                        }
                        ringPath.rewind()
                        ringPath.fillType = android.graphics.Path.FillType.WINDING
                        addInsetShape(ringPath, depth)
                        paint.alpha = 255
                        canvas.drawPath(ringPath, paint)
                    }
                }
            })
            if (glowIntensity > 0f) Box(
                Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val (rect, geometryCorner) = surfaceRect(size)
                        val cornerPx = if (geometry != null) geometryCorner else corner.toPx()
                        val clearUntil = shadowClearUntil(rect, cornerPx, camera(), MediaCameraClearance.toPx())
                        val mask = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.25f to Color.White.copy(alpha = 0.08f),
                            0.5f to Color.White.copy(alpha = 0.3f),
                            0.75f to Color.White.copy(alpha = 0.7f),
                            1f to Color.White,
                            startY = clearUntil,
                            endY = clearUntil + 72.dp.toPx(),
                        )
                        onDrawWithContent {
                            if (rect.width > 0f && rect.height > 0f) {
                                // The glow is already clipped to the surface path. Limit
                                // the mask buffer to that same region, not the viewport.
                                val canvas = drawContext.canvas.nativeCanvas
                                val layer = canvas.saveLayer(rect.left, rect.top, rect.right, rect.bottom, null)
                                try {
                                    drawContent()
                                    drawRect(mask, topLeft = rect.topLeft, size = rect.size, blendMode = BlendMode.DstIn)
                                } finally {
                                    canvas.restoreToCount(layer)
                                }
                            }
                        }
                    }
                    .drawBehind {
                        if (glowIntensity <= 0f) return@drawBehind
                        val (rect, geometryCorner) = surfaceRect(size)
                        if (rect.width <= 0f || rect.height <= 0f) return@drawBehind
                        val cornerPx = (if (geometry != null) geometryCorner else corner.toPx())
                            .coerceIn(0f, minOf(rect.width, rect.height) / 2f)
                        val bottomPx = bottomCorner(cornerPx)
                        cardPath.rewind()
                        cardPath.addRoundRect(RoundRect(rect, CornerRadius(cornerPx), CornerRadius(cornerPx), CornerRadius(bottomPx), CornerRadius(bottomPx)))
                        clipPath(cardPath) {
                            val accentColor = accentState.value
                            val tame = if (accentColor.luminance() > 0.8f) 0.4f else 1f
                            val radius = (40.dp.toPx() * glowSize).coerceAtMost(rect.height * 0.4f * glowSize.coerceAtLeast(1f))
                            val dy = (-14).dp.toPx() * glowSize.coerceAtMost(1f)
                            val source = glowSourceState.value
                            if (source != null) {
                                val band = min(rect.height * 0.55f, MovingGlowBand.toPx())
                                drawMovingGlow(
                                    area = Rect(rect.left, rect.bottom - band, rect.right, rect.bottom),
                                    color = accentColor,
                                    strength = (glowIntensity * tame).coerceIn(0f, 1.5f),
                                    glowSize = glowSize,
                                    frame = movingGlowFrame(glowClock.value, source.beat, source.positionMs, true),
                                    lights = source.lights,
                                    fromBottom = true,
                                    hsv = hsv,
                                )
                            } else {
                                innerGlow(softGlow, rect, cornerPx, bottomPx, accentColor.copy(alpha = (0.6f * glowIntensity * tame).coerceAtMost(1f)), radius, 4.dp.toPx(), dy)
                            }
                            if (glowRim) {
                                innerGlow(rimGlow, rect, cornerPx, bottomPx, accentColor.copy(alpha = (0.5f * glowIntensity * tame).coerceAtMost(1f)), 3.dp.toPx(), 0f, 0f)
                            }
                        }
                    },
            )
        }
        Box(
            Modifier.matchParentSize().drawWithCache {
                val spot = camera()
                val (rect, geometryCorner) = surfaceRect(size)
                val cornerPx = (if (geometry != null) geometryCorner else corner.toPx())
                    .coerceIn(0f, minOf(rect.width, rect.height).coerceAtLeast(0f) / 2f)
                val bottomPx = bottomCorner(cornerPx)
                val clip = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(cornerPx), CornerRadius(cornerPx), CornerRadius(bottomPx), CornerRadius(bottomPx))) }
                val clearance = MediaCameraClearance.toPx()
                onDrawBehind {
                    if (spot != null && spot.radius > 0f && rect.width > 0f && rect.height > 0f) {
                        clipPath(clip) { drawCircle(Color.Black, radius = spot.radius + clearance, center = spot.center) }
                    }
                }
            },
        )
    }
}

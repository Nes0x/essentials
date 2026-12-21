package com.sameerasw.essentials.island.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.NotificationGestures
import com.sameerasw.essentials.island.model.PanelAction
import kotlin.math.abs
import kotlin.math.roundToInt

/** Small opt-in touch windows; the visible Island keeps its own input. */
internal class NotificationEdge(private val context: Context, private val wm: WindowManager) {
    private data class Placement(val rect: EdgeRect, val bandTop: Int, val below: Boolean)
    private data class Attached(val view: View, val placement: Placement)
    private val strips = mutableMapOf<EdgePiece, Attached>()
    private val highlights = mutableMapOf<EdgePiece, Attached>()
    private val main = Handler(Looper.getMainLooper())
    private var previewing = false
    private val endPreview = Runnable { clearPreview() }

    fun update(settings: NotificationGestures, enabled: Boolean, island: EdgeRect?) {
        if (!enabled) return remove()
        val density = context.resources.displayMetrics.density
        val display = displayTop()
        val frame = notificationEdgeFrame(display.width, settings.edge, display.barHeight,
            (12 * density).roundToInt(), settings.belowStatusBar) ?: return remove()
        val pieces = edgePieces(frame.zone(display.width, settings.right), island)
            .mapValues { (_, rect) -> Placement(rect, frame.top, settings.belowStatusBar) }
        sync(strips, pieces, touchable = true)
        if (previewing) updateHighlights()
    }

    fun showPreview() {
        if (strips.isEmpty()) return
        previewing = true
        updateHighlights()
        main.removeCallbacks(endPreview)
        main.postDelayed(endPreview, PREVIEW_MS)
    }

    private fun updateHighlights() =
        sync(highlights, strips.mapValues { it.value.placement }, touchable = false)

    private fun sync(
        windows: MutableMap<EdgePiece, Attached>,
        target: Map<EdgePiece, Placement>,
        touchable: Boolean,
    ) {
        (windows.keys - target.keys).forEach { piece -> windows.remove(piece)?.let(::detach) }
        for ((piece, placement) in target) {
            val current = windows[piece]
            if (current?.placement == placement) continue
            val lp = params(placement, touchable)
            if (current != null) {
                try {
                    wm.updateViewLayout(current.view, lp)
                    windows[piece] = current.copy(placement = placement)
                    continue
                } catch (e: Exception) {
                    Log.w(TAG, "Top-edge gesture window could not update", e)
                    windows.remove(piece)?.let(::detach)
                }
            }
            val view = if (touchable) createStrip() else View(context).apply {
                setBackgroundColor(PREVIEW_COLOR)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            runCatching { wm.addView(view, lp) }
                .onSuccess { windows[piece] = Attached(view, placement) }
                .onFailure { Log.w(TAG, "Top-edge gesture window could not attach", it) }
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun createStrip() = View(context).apply {
        val density = context.resources.displayMetrics.density
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var tracking = false
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    tracking = true
                }
                MotionEvent.ACTION_MOVE -> if (tracking) {
                    val dx = abs(event.rawX - startX)
                    val dy = event.rawY - startY
                    if (dx > slop && dx >= dy) tracking = false
                    else if (dy > maxOf(3 * slop.toFloat(), 32 * density)) {
                        tracking = false
                        IslandShade.dispatch(PanelAction.SELECTED, startY)
                    }
                }
                else -> tracking = false
            }
            true
        }
    }

    private fun params(placement: Placement, touchable: Boolean): WindowManager.LayoutParams {
        val rect = placement.rect
        return WindowManager.LayoutParams(
            rect.width, rect.height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = if (touchable) TAG else "NotificationEdgePreview"
            gravity = Gravity.TOP or Gravity.LEFT
            x = rect.left
            if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            y = rect.top
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (placement.below) {
                y -= placement.bandTop // Older Android already offsets the content area.
            } else {
                flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
    }

    private data class DisplayTop(val width: Int, val barHeight: Int)

    @Suppress("DEPRECATION")
    @android.annotation.SuppressLint("DiscouragedApi")
    private fun displayTop(): DisplayTop {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.maximumWindowMetrics
            val top = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout(),
            ).top
            return DisplayTop(metrics.bounds.width(), top)
        }
        val metrics = android.util.DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(metrics)
        val res = context.resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        val barHeight = if (id != 0) res.getDimensionPixelSize(id) else (24 * metrics.density).roundToInt()
        return DisplayTop(metrics.widthPixels, barHeight)
    }

    private fun detach(window: Attached) {
        runCatching { wm.removeViewImmediate(window.view) }
    }

    private fun clearPreview() {
        previewing = false
        highlights.values.forEach(::detach)
        highlights.clear()
    }

    fun remove() {
        main.removeCallbacks(endPreview)
        clearPreview()
        strips.values.forEach(::detach)
        strips.clear()
    }

    private companion object {
        const val TAG = "NotificationEdge"
        const val PREVIEW_MS = 2500L
        const val PREVIEW_COLOR = -2009872390
    }
}

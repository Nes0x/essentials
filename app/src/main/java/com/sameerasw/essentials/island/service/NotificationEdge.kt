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
import kotlin.math.roundToInt

/** Small opt-in touch windows; the visible Island keeps its own input. */
internal class NotificationEdge(
    private val context: Context,
    private val wm: WindowManager,
    private val canOpen: () -> Boolean,
    private val requiresLongPull: () -> Boolean,
) {
    private data class Attached(val view: View, val rect: EdgeRect, val touchable: Boolean)
    private val strips = mutableMapOf<EdgePiece, Attached>()
    private val highlights = mutableMapOf<EdgePiece, Attached>()
    private val main = Handler(Looper.getMainLooper())
    private var previewing = false
    private var displayGeometry: DisplayTop? = null
    private val endPreview = Runnable { clearPreview() }

    fun invalidateDisplayGeometry() { displayGeometry = null }

    fun zone(settings: NotificationGestures, enabled: Boolean, belowStatusBar: Boolean): EdgeRect? {
        if (!enabled) return null
        val density = context.resources.displayMetrics.density
        val display = displayGeometry ?: displayTop().also { displayGeometry = it }
        val topInset = if (belowStatusBar) maxOf(display.barHeight, display.gestureTop, (24 * density).roundToInt()) else display.barHeight
        val bandHeight = ((if (belowStatusBar) 20 else 12) * density).roundToInt()
        return notificationEdgeFrame(display.width, settings.edge, topInset,
            bandHeight, belowStatusBar)?.zone(display.width, settings.right)
    }

    fun update(zone: EdgeRect?, island: EdgeRect?, mode: NotificationEdgeMode) {
        if (zone == null || mode == NotificationEdgeMode.OFF) return remove()
        val pieces = edgePieces(zone, island)
        val touchable = mode == NotificationEdgeMode.ARMED
        sync(strips, pieces, touchable = touchable, preview = false)
        if (!touchable) clearPreview() else if (previewing) updateHighlights()
    }

    fun showPreview() {
        if (strips.values.none { it.touchable }) return
        previewing = true
        updateHighlights()
        main.removeCallbacks(endPreview)
        main.postDelayed(endPreview, PREVIEW_MS)
    }

    private fun updateHighlights() =
        sync(highlights, strips.filterValues { it.touchable }.mapValues { it.value.rect }, touchable = false, preview = true)

    private fun sync(
        windows: MutableMap<EdgePiece, Attached>,
        target: Map<EdgePiece, EdgeRect>,
        touchable: Boolean,
        preview: Boolean,
    ) {
        (windows.keys - target.keys).forEach { piece -> windows.remove(piece)?.let(::detach) }
        for ((piece, rect) in target) {
            val current = windows[piece]
            if (current != null && current.rect == rect && current.touchable == touchable) continue
            val lp = params(rect, touchable, preview)
            if (current != null) {
                try {
                    wm.updateViewLayout(current.view, lp)
                    windows[piece] = current.copy(rect = rect, touchable = touchable)
                    continue
                } catch (e: Exception) {
                    Log.w(TAG, "Top-edge gesture window could not update", e)
                    windows.remove(piece)?.let(::detach)
                }
            }
            val view = if (!preview) createStrip() else View(context).apply {
                setBackgroundColor(PREVIEW_COLOR)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            runCatching { wm.addView(view, lp) }
                .onSuccess { windows[piece] = Attached(view, rect, touchable) }
                .onFailure { Log.w(TAG, "Top-edge gesture window could not attach", it) }
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun createStrip() = View(context).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val density = context.resources.displayMetrics.density
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var distance = 0f
        var startX = 0f
        var startY = 0f
        var tracking = false
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    tracking = canOpen()
                    // A bar revealed mid-swipe must not turn a short pull into a panel action.
                    if (tracking) distance = notificationEdgeOpenDistance(density, slop.toFloat(), requiresLongPull())
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> if (tracking) {
                    if (!canOpen()) {
                        tracking = false
                        return@setOnTouchListener true
                    }
                    when (notificationEdgeDrag(event.rawX - startX, event.rawY - startY, distance)) {
                        EdgeDrag.OPEN -> {
                            tracking = false
                            IslandShade.dispatch(PanelAction.SELECTED, startY, fromEdge = true)
                        }
                        EdgeDrag.CANCEL -> tracking = false
                        EdgeDrag.WAIT -> Unit
                    }
                    if (event.actionMasked == MotionEvent.ACTION_UP) tracking = false
                }
                else -> tracking = false
            }
            event.actionMasked != MotionEvent.ACTION_DOWN || tracking
        }
    }

    private fun params(rect: EdgeRect, touchable: Boolean, preview: Boolean): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            rect.width, rect.height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = if (preview) "NotificationEdgePreview" else TAG
            gravity = Gravity.TOP or Gravity.LEFT
            x = rect.left
            if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            y = rect.top
            // Use screen coordinates even before the system bar is visible.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private data class DisplayTop(val width: Int, val barHeight: Int, val gestureTop: Int = 0)

    @Suppress("DEPRECATION")
    @android.annotation.SuppressLint("DiscouragedApi")
    private fun displayTop(): DisplayTop {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.maximumWindowMetrics
            val top = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout(),
            ).top
            val gestureTop = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemGestures() or WindowInsets.Type.mandatorySystemGestures(),
            ).top
            return DisplayTop(metrics.bounds.width(), top, gestureTop)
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

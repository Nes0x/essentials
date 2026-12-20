package com.sameerasw.essentials.island.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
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

/** A narrow opt-in strip. System gestures outside this window remain untouched. */
internal class NotificationEdge(private val context: Context, private val wm: WindowManager) {
    private var view: View? = null
    private data class Geometry(val frame: NotificationEdgeFrame, val right: Boolean, val below: Boolean)
    private var geometry: Geometry? = null

    fun update(settings: NotificationGestures, enabled: Boolean) {
        if (!enabled) return remove()
        val density = context.resources.displayMetrics.density
        val display = displayTop()
        val frame = notificationEdgeFrame(
            display.width,
            settings.edge,
            display.barHeight,
            (12 * density).roundToInt(),
            settings.belowStatusBar,
        ) ?: return remove()
        val target = Geometry(frame, settings.right, settings.belowStatusBar)
        if (geometry == target) return
        remove()
        val strip = View(context)
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var tracking = false
        strip.setOnTouchListener { _, event ->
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
        val params = WindowManager.LayoutParams(
            frame.width,
            frame.height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = TAG
            gravity = Gravity.TOP or (if (settings.right) Gravity.RIGHT else Gravity.LEFT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Both modes use screen-relative coordinates, so the inset is never counted twice.
                flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                y = frame.top
            } else if (!settings.belowStatusBar) {
                flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        runCatching { wm.addView(strip, params) }
            .onSuccess { view = strip; geometry = target }
            .onFailure { Log.w(TAG, "Top-edge gesture window could not attach", it) }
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

    fun remove() {
        view?.let { runCatching { wm.removeViewImmediate(it) } }
        view = null
        geometry = null
    }

    private companion object {
        const val TAG = "NotificationEdge"
    }
}
